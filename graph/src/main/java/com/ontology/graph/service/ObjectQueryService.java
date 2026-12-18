package com.ontology.graph.service;

import static com.ontology.graph.query.QueryParser.*;
import static com.ontology.graph.service.TgCypherGenerator.esc;

import com.ontology.graph.expression.FieldExpressionEvaluator;
import com.ontology.graph.model.dto.ObjectInstantiateResult;
import com.ontology.graph.model.dto.ObjectModelInfo;
import com.ontology.graph.model.dto.ObjectQueryBatchRequest;
import com.ontology.graph.model.dto.ObjectQueryBatchResult;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.ObjectQueryResult;
import com.ontology.graph.model.dto.ObjectSelector;
import com.ontology.graph.model.dto.RenderQueryResult;
import com.ontology.graph.model.dto.RenderQueryResult.TgEdge;
import com.ontology.graph.model.dto.RenderQueryResult.TgNode;
import com.ontology.graph.model.onto.OntologyRelation;
import com.ontology.graph.query.SubgraphExecutor;
import com.ontology.graph.storage.TtlCache;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ObjectQueryService {
    private final OntologyModelClient ontologyClient;
    private final ObjectMappingService mappings;
    private final TuGraphClient client;
    private final SubgraphExecutor executor;
    private final TtlCache<String, List<ObjectSelector>> cache = new TtlCache<>(60000);

    public List<ObjectSelector> selectors() {
        return cache.getOrLoad("__all__", this::buildSelectors);
    }

    public synchronized int refresh() {
        mappings.reload();
        cache.clear();
        return selectors().size();
    }

    private List<ObjectSelector> buildSelectors() {
        Map<String, ObjectSelector> out = new LinkedHashMap<>();
        for (var om : mappings.getConfig().getOntologyMappings())
            for (var m : om.getObjects().values()) {
                var s = new ObjectSelector();
                BeanUtils.copyProperties(m, s, "fieldMappings");
                s.setObjectId(m.getId());
                s.setObjectName(m.getName());
                s.setOntologyId(om.getOntologyId());
                s.setOntologyName(om.getOntologyName());
                s.setGraph(first(m.getGraph(), om.getGraph()));
                for (var f : m.getFieldMappings()) {
                    var field = new ObjectSelector.FieldInfo();
                    field.setName(f.getFieldName());
                    field.setDataType(f.getDataType());
                    field.setExpression(f.getExpression());
                    s.getFields().add(field);
                }
                if (client.isEnabled())
                    try {
                        var raw =
                                client.executeCypher(
                                        s.getGraph(),
                                        "MATCH (n:"
                                                + esc(m.getTgLabel())
                                                + ") RETURN n."
                                                + esc(m.getTgKeyField())
                                                + " LIMIT 20",
                                        null);
                        for (var row : raw.rows)
                            if (!row.isEmpty() && row.get(0) != null)
                                s.getSampleKeys().add(row.get(0).toString());
                    } catch (RuntimeException e) {
                        s.setDescription(e.getMessage());
                    }
                out.putIfAbsent(m.getName(), s);
            }
        return new ArrayList<>(out.values());
    }

    public ObjectModelInfo objectInfo(String name) {
        var s =
                selectors().stream()
                        .filter(x -> name.equals(x.getObjectName()) || name.equals(x.getObjectId()))
                        .findFirst()
                        .orElseThrow();
        var info = new ObjectModelInfo();
        BeanUtils.copyProperties(s, info, "fields");
        info.setPrimaryKey(s.getTgKeyField());
        for (var f : s.getFields()) {
            var field = new ObjectModelInfo.FieldInfo();
            BeanUtils.copyProperties(f, field);
            field.setDialect(dialect(f.getExpression()));
            info.getFields().add(field);
        }
        return info;
    }

    private String dialect(String expr) {
        if (expr == null || expr.isBlank()) return null;
        String s = expr.trim().toUpperCase(Locale.ROOT);
        return s.startsWith("MATCH ") ? "CYPHER" : s.startsWith("PROMQL") ? "PROMQL" : "SQL";
    }

    public ObjectInstantiateResult instantiate(String name) {
        long start = System.currentTimeMillis();
        var info = objectInfo(name);
        var r = new ObjectInstantiateResult();
        var obj = new ObjectInstantiateResult.ObjectInfo();
        BeanUtils.copyProperties(info, obj);
        r.setObject(obj);
        for (var f : info.getFields()) {
            var field = new ObjectInstantiateResult.FieldDef();
            BeanUtils.copyProperties(f, field);
            r.getFields().add(field);
            if (f.getDialect() != null) r.setExprCount(r.getExprCount() + 1);
        }
        r.setFieldCount(r.getFields().size());
        if (client.isEnabled()) {
            var data =
                    client.executeCypher(
                            info.getGraph(),
                            "MATCH (n:" + esc(info.getTgLabel()) + ") RETURN n LIMIT 20",
                            null);
            var g = new RenderQueryResult();
            for (var row : data.rows) new TgResultNormalizer().normalizeRow(row, g, true, true);
            for (var n : g.getNodes()) {
                var inst = new ObjectInstantiateResult.Instance();
                inst.setKey(
                        Objects.toString(n.getProperties().get(info.getTgKeyField()), n.getId()));
                inst.setProps(n.getProperties());
                for (var f : r.getFields()) {
                    if (f.getDialect() == null) continue;
                    try {
                        Object value =
                                switch (f.getDialect()) {
                                    case "CYPHER" ->
                                            client.executeCypher(
                                                            info.getGraph(),
                                                            f.getExpression()
                                                                    .replace(
                                                                            "${instanceKey}",
                                                                            "$key"),
                                                            Map.of("key", inst.getKey()))
                                                    .maps();
                                    case "SQL" ->
                                            FieldExpressionEvaluator.evaluate(
                                                    f.getExpression(), inst.getProps());
                                    default -> throw new IllegalArgumentException("不支持的表达式方言");
                                };
                        if (value instanceof String s && s.startsWith("ERROR:"))
                            throw new IllegalArgumentException(s);
                        inst.getExprFields().put(f.getName(), value);
                        r.setOkCount(r.getOkCount() + 1);
                    } catch (Exception e) {
                        inst.getExprErrors().add(f.getName() + " " + e.getMessage());
                        r.setFailCount(r.getFailCount() + 1);
                    }
                }
                r.getInstances().add(inst);
            }
        } else r.getWarnings().add("TuGraph 未启用");
        r.setInstanceCount(r.getInstances().size());
        r.setElapsedMs(System.currentTimeMillis() - start);
        return r;
    }

    public ObjectQueryResult query(ObjectQueryRequest req) {
        return executor.execute(req);
    }

    public ObjectQueryBatchResult batchQuery(ObjectQueryBatchRequest req) {
        long start = System.currentTimeMillis();
        var r = new ObjectQueryBatchResult();
        var names =
                req.getObjectNames().stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();
        var keys =
                req.getInstanceKeys().stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .distinct()
                        .toList();
        r.setObjectName(String.join(",", names));
        r.setTotalKeys(keys.size());
        Map<String, TgNode> nodes = new LinkedHashMap<>();
        Map<String, TgEdge> edges = new LinkedHashMap<>();
        if (names.size() != 1 && names.size() != keys.size())
            r.getWarnings().add("对象和实例键数量不匹配，按较短列表配对");
        for (int i = 0;
                i < (names.size() == 1 ? keys.size() : Math.min(names.size(), keys.size()));
                i++) {
            var item = new ObjectQueryBatchResult.Item();
            String name = names.get(names.size() == 1 ? 0 : i), key = keys.get(i);
            item.setObjectName(name);
            item.setInstanceKey(key);
            long t = System.currentTimeMillis();
            try {
                var q = new ObjectQueryRequest();
                q.setObjectName(name);
                q.setInstanceKey(key);
                q.setGraph(req.getGraph());
                var result = query(q);
                item.setResult(result);
                item.setSuccess(true);
                item.setNodeCount(result.getNodes().size());
                item.setEdgeCount(result.getEdges().size());
                r.setSuccessCount(r.getSuccessCount() + 1);
                for (var n : result.getNodes())
                    nodes.putIfAbsent(n.getGraph() + ":" + n.getId(), n);
                for (var e : result.getEdges())
                    edges.putIfAbsent(result.getGraph() + ":" + e.getId(), e);
            } catch (Exception e) {
                item.setError(e.getMessage());
                r.setFailCount(r.getFailCount() + 1);
            }
            item.setElapsedMs(System.currentTimeMillis() - t);
            r.getResults().add(item);
        }
        r.getMergedNodes().addAll(nodes.values());
        r.getMergedEdges().addAll(edges.values());
        r.setMergedNodeCount(nodes.size());
        r.setMergedEdgeCount(edges.size());
        r.setElapsedMs(System.currentTimeMillis() - start);
        return r;
    }

    public RenderQueryResult ontologyGraph() {
        return ontologyGraph(null, 2, "both");
    }

    public RenderQueryResult ontologyGraph(String objectName, Integer depth, String direction) {
        var r = new RenderQueryResult();
        r.setQueryName("本体图");
        for (var om : mappings.getConfig().getOntologyMappings()) {
            if (first(objectName) != null && om.findObject(objectName) == null) continue;
            List<OntologyRelation> relations = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            if (ontologyClient.configured())
                try {
                    if (first(objectName) == null)
                        relations = ontologyClient.listRelations(om.getOntologyId());
                    else {
                        var exp =
                                ontologyClient.relationExplore(
                                        om.getOntologyId(),
                                        objectName,
                                        clamp(depth, 2, 5),
                                        direction);
                        relations = exp.getRelations();
                        for (var o : exp.getObjects()) ids.add(o.getId());
                    }
                } catch (Exception e) {
                    r.getWarnings().add(e.toString());
                }
            for (var o : om.getObjects().values()) {
                if (!ids.isEmpty() && !ids.contains(o.getId())) continue;
                var n = new TgNode();
                n.setId(o.getId());
                n.setLabel(o.getName());
                n.setObjectName(o.getName());
                n.setObjectDisplayName(o.getDisplayName());
                n.setCategory(o.getCategory());
                n.setGraph(o.getGraph());
                n.getProperties().put("ontologyId", om.getOntologyId());
                n.getProperties().put("tgLabel", o.getTgLabel());
                n.getProperties().put("primaryKey", o.getTgKeyField());
                n.getProperties().put("isStart", Objects.equals(objectName, o.getName()));
                r.getNodes().add(n);
            }
            for (var rel : relations) {
                var e = new TgEdge();
                e.setSource(rel.getFrom());
                e.setTarget(rel.getTo());
                e.setLabel(rel.getName());
                e.setId(rel.getId());
                e.setDirection("OUT");
                r.getEdges().add(e);
            }
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("id", om.getOntologyId());
            meta.put("name", om.getOntologyName());
            meta.put("graph", om.getGraph());
            meta.put("objectCount", om.getObjects().size());
            meta.put("edgeCount", relations.size());
            r.getOntologies().add(meta);
        }
        return r;
    }

    public RenderQueryResult ontologyInstanceGraph(String id, Integer perClass, Integer perEdge) {
        var r = new RenderQueryResult();
        r.setQueryName("本体实例子图");
        if (!client.isEnabled()) {
            r.getWarnings().add("TuGraph 未启用");
            return r;
        }
        for (var om : mappings.getConfig().getOntologyMappings()) {
            if (first(id) != null
                    && !id.equals(om.getOntologyId())
                    && !id.equals(om.getOntologyName())) continue;
            var g = new RenderQueryResult();
            g.setGraph(om.getGraph());
            var scripts = new ArrayList<String>();
            for (var m : om.getObjects().values())
                scripts.add(
                        "MATCH (n:"
                                + esc(m.getTgLabel())
                                + ") RETURN n LIMIT "
                                + clamp(perClass, 15, 100));
            for (var rel : om.getRelations().values())
                scripts.add(
                        "MATCH p=()-[:"
                                + esc(rel.getTgEdge())
                                + "]->() RETURN p LIMIT "
                                + clamp(perEdge, 500, 2000));
            for (String script : scripts)
                try {
                    var raw = client.executeCypher(om.getGraph(), script, null);
                    for (var row : raw.rows)
                        new TgResultNormalizer().normalizeRow(row, g, true, true);
                    r.setExecuted(true);
                } catch (Exception ex) {
                    r.getWarnings().add(ex.getMessage());
                }
            Map<String, String> ids = new HashMap<>();
            Set<String> seen = new HashSet<>();
            for (var n : g.getNodes()) {
                var mapping =
                        om.getObjects().values().stream()
                                .filter(o -> o.getTgLabel().equals(n.getLabel()))
                                .findFirst()
                                .orElse(null);
                String key =
                        mapping == null
                                ? n.getId()
                                : Objects.toString(
                                        n.getProperties().get(mapping.getTgKeyField()), n.getId());
                String uid = om.getGraph() + ":" + n.getLabel() + ":" + key;
                ids.put(n.getId(), uid);
                n.setId(uid);
                if (seen.add(uid)) r.getNodes().add(n);
            }
            for (var e : g.getEdges()) {
                e.setSource(ids.get(e.getSource()));
                e.setTarget(ids.get(e.getTarget()));
                e.setId(om.getGraph() + ":" + e.getId());
                if (e.getSource() != null && e.getTarget() != null) r.getEdges().add(e);
            }
        }
        return r;
    }
}
