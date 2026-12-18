package com.ontology.graph.query;

import static com.ontology.graph.query.QueryParser.*;
import static com.ontology.graph.service.TgCypherGenerator.*;

import com.ontology.graph.expression.FieldExpressionEvaluator;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.ObjectQueryResult;
import com.ontology.graph.model.dto.RenderQueryResult;
import com.ontology.graph.model.dto.RenderQueryResult.TgNode;
import com.ontology.graph.model.mapping.ObjectMapping;
import com.ontology.graph.model.mapping.OntologyMapping;
import com.ontology.graph.model.onto.OntologyRelation;
import com.ontology.graph.service.ObjectMappingService;
import com.ontology.graph.service.OntologyModelClient;
import com.ontology.graph.service.TgResultNormalizer;
import com.ontology.graph.service.TuGraphClient;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

@Component
@RequiredArgsConstructor
public class SubgraphExecutor {
    private final OntologyModelClient ontologyClient;
    private final ObjectMappingService mappingService;
    private final TuGraphClient client;
    private static final int MAX_GRAPH_NODES = 150;

    private record Step(TgNode node, ObjectMapping mapping, int level) {}

    public ObjectQueryResult execute(ObjectQueryRequest req) {
        var om = mappingService.findOntologyByObject(req.getObjectName());
        if (om == null) throw new IllegalArgumentException("找不到对象 " + req.getObjectName());
        List<OntologyRelation> rels = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (ontologyClient.configured())
            try {
                rels.addAll(
                        ontologyClient
                                .relationExplore(
                                        om.getOntologyId(),
                                        req.getObjectName(),
                                        clamp(req.getMaxDepth(), 2, 5),
                                        req.getDirection())
                                .getRelations());
            } catch (Exception e) {
                warnings.add(e.getMessage());
            }
        var r = executeWithSkeleton(req, om, rels);
        r.getWarnings().addAll(warnings);
        return r;
    }

    public ObjectQueryResult executeWithSkeleton(
            ObjectQueryRequest req, OntologyMapping om, List<OntologyRelation> rels) {
        long started = System.currentTimeMillis();
        var m = om.findObject(req.getObjectName());
        if (m == null || first(req.getInstanceKey()) == null)
            throw new IllegalArgumentException("缺少对象映射或实例键");
        String graph =
                first(
                        req.getGraph(),
                        m.getGraph(),
                        om.getGraph(),
                        client.effectiveProps().getDefaultGraph());
        var r = new ObjectQueryResult();
        r.setObjectName(m.getName());
        r.setObjectId(m.getId());
        r.setDisplayName(m.getDisplayName());
        r.setGraph(graph);
        r.setTgLabel(m.getTgLabel());
        r.setTgKeyField(m.getTgKeyField());
        r.setOntologyId(om.getOntologyId());
        r.setOntologyName(om.getOntologyName());
        r.setInstanceKey(req.getInstanceKey());
        int depth = clamp(req.getMaxDepth(), 2, 5), limit = clamp(req.getLimit(), 100, 500);
        var trace =
                new ObjectQueryResult.TraceStep(
                        1, "本体关系", "OK", System.currentTimeMillis() - started);
        trace.getDetail().put("relations", rels.size());
        r.getTrace().add(trace);
        String root =
                "MATCH (n:"
                        + esc(m.getTgLabel())
                        + ") WHERE n."
                        + esc(m.getTgKeyField())
                        + " = $key RETURN n LIMIT 1";
        var log = new StringJoiner(";\n");
        log.add(root);
        r.setGeneratedCypher(root);
        if (!client.isEnabled()) {
            r.getWarnings().add("TuGraph 未启用，仅预览");
            return r;
        }
        var g = new RenderQueryResult();
        g.setGraph(graph);
        var normalizer = new TgResultNormalizer();
        var raw = client.executeCypher(graph, root, Map.of("key", req.getInstanceKey()));
        r.setRawResult(raw);
        r.setExecuted(true);
        for (var row : raw.rows) normalizer.normalizeRow(row, g, true, req.isIncludeEdgeProps());
        if (g.getNodes().isEmpty()) {
            r.getWarnings().add("没有匹配实例");
            return r;
        }
        var start = g.getNodes().get(0);
        r.setRootNodeId(start.getId());
        var queue = new ArrayDeque<Step>();
        queue.add(new Step(start, m, 0));
        var visited = new HashSet<String>();
        visited.add(start.getId());
        while (!queue.isEmpty()) {
            var step = queue.remove();
            var node = step.node();
            var current = step.mapping();
            node.setCategory(current.getCategory());
            node.setObjectName(current.getName());
            node.setObjectDisplayName(current.getDisplayName());
            if (req.isIncludeNodeProps()) enrich(node, current, r);
            else node.setProperties(new LinkedHashMap<>());
            if (step.level() >= depth || visited.size() >= MAX_GRAPH_NODES) continue;
            for (var rel : rels) {
                String id = rel.involves(current.getId()) ? current.getId() : current.getName();
                if (!rel.involves(id)) continue;
                boolean out = rel.isSource(id);
                if (out && "backward".equals(req.getDirection())
                        || !out && "forward".equals(req.getDirection())) continue;
                var other = om.findObject(out ? rel.getTo() : rel.getFrom());
                if (other == null) continue;
                var rm = om.findRelation(rel.getName());
                String edge =
                        first(
                                rel.getTugraphEdge(),
                                rm == null ? null : rm.getTgEdge(),
                                rel.getName());
                if (edge == null) continue;
                var ex = new ObjectQueryResult.RelationExplain();
                ex.setRelationName(rel.getName());
                ex.setRelationDisplayName(rel.display());
                ex.setTargetObjectName(other.getName());
                ex.setTargetDisplayName(other.getDisplayName());
                ex.setTargetTgLabel(other.getTgLabel());
                ex.setTgEdge(edge);
                ex.setLinkType(rel.getLinkType());
                ex.setDirection(out ? "OUT" : "IN");
                ex.setJoinColumns(
                        String.join(",", rel.getFromColumns())
                                + " -> "
                                + String.join(",", rel.getToColumns()));
                r.getRelations().add(ex);
                int remaining = Math.min(limit, MAX_GRAPH_NODES - visited.size());
                if (remaining <= 0) break;
                String query =
                        "MATCH (n)"
                                + (out ? "-" : "<-")
                                + "[e:"
                                + esc(edge)
                                + "]"
                                + (out ? "->" : "-")
                                + "(m:"
                                + esc(other.getTgLabel())
                                + ") WHERE id(n)=$id RETURN e,m LIMIT "
                                + remaining;
                log.add(query);
                try {
                    int before = g.getNodes().size();
                    var result =
                            client.executeCypher(
                                    graph, query, Map.of("id", Long.parseLong(node.getId())));
                    for (var row : result.rows)
                        normalizer.normalizeRow(row, g, true, req.isIncludeEdgeProps());
                    for (int i = before; i < g.getNodes().size(); i++) {
                        var next = g.getNodes().get(i);
                        if (visited.add(next.getId()))
                            queue.add(new Step(next, other, step.level() + 1));
                    }
                } catch (Exception e) {
                    r.getWarnings().add(edge + " " + e.getMessage());
                }
            }
        }
        r.setGeneratedCypher(log.toString());
        r.setNodes(g.getNodes());
        r.setEdges(g.getEdges());
        r.setElapsedMs(System.currentTimeMillis() - started);
        r.getTrace().add(new ObjectQueryResult.TraceStep(2, "实例展开", "OK", r.getElapsedMs()));
        return r;
    }

    private void enrich(TgNode n, ObjectMapping mapping, ObjectQueryResult r) {
        var fields = new LinkedHashMap<String, Object>();
        for (var f : mapping.getFieldMappings()) {
            String expr = f.getExpression();
            if (expr == null || expr.isBlank()) continue;
            var q = new ObjectQueryResult.FieldQueryExplain();
            q.setFieldName(f.getFieldName());
            q.setExpression(expr);
            q.setDataType(f.getDataType());
            try {
                if (expr.trim().toUpperCase(Locale.ROOT).startsWith("MATCH ")) {
                    String script = expr.replace("${instanceKey}", "$key");
                    q.setSubstitutedCypher(script);
                    q.setRows(
                            client.executeCypher(
                                            r.getGraph(),
                                            script,
                                            Map.of(
                                                    "key",
                                                    n.getProperties().get(mapping.getTgKeyField())))
                                    .maps());
                } else {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("value", FieldExpressionEvaluator.evaluate(expr, n.getProperties()));
                    q.getRows().add(row);
                }
                q.setExecuted(true);
            } catch (Exception e) {
                q.setError(e.getMessage());
            }
            r.getFieldQueries().add(q);
            fields.put(f.getFieldName(), q.getRows());
        }
        if (!fields.isEmpty()) {
            var props = new LinkedHashMap<>(n.getProperties());
            props.put("__fieldData", fields);
            n.setProperties(props);
        }
    }
}
