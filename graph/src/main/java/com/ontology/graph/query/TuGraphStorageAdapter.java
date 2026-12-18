package com.ontology.graph.query;

import static com.ontology.graph.service.TgCypherGenerator.esc;

import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.model.dto.GraphQueryResult;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.PathResult;
import com.ontology.graph.model.dto.RenderQueryResult;
import com.ontology.graph.model.dto.RenderQueryResult.TgNode;
import com.ontology.graph.service.ObjectMappingService;
import com.ontology.graph.service.TgCypherGenerator;
import com.ontology.graph.service.TgResultNormalizer;
import com.ontology.graph.service.TuGraphClient;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TuGraphStorageAdapter implements StorageAdapter {
    private final TuGraphClient client;
    private final ObjectMappingService mappings;
    private final SubgraphExecutor executor;

    public boolean supports(StorageBackend backend) {
        return backend == StorageBackend.TUGRAPH;
    }

    public GraphQueryResult execute(GraphQueryRequest req, QueryIR ir, QueryPlan plan) {
        var r = new GraphQueryResult();
        r.setGraph(ir.getGraph());
        r.setQueryType(ir.getType().code());
        var start = ir.getStart();
        var m = start.getMapping();
        r.setRootNodeId(start.getNodeId());
        if (m != null) {
            r.setObjectName(m.getName());
            r.setObjectDisplayName(m.getDisplayName());
            r.setTgLabel(m.getTgLabel());
            r.setTgKeyField(m.getTgKeyField());
            r.setInstanceKey(start.getInstanceKey());
            if (ir.getType() == QueryType.DIRECT_RELATIONS) {
                var q = new ObjectQueryRequest();
                q.setGraph(ir.getGraph());
                q.setMaxDepth(1);
                q.setDirection(ir.getDirection());
                q.setLimit(ir.getLimit());
                q.setObjectName(m.getName());
                q.setInstanceKey(start.getInstanceKey());
                q.setIncludeNodeProps(ir.isIncludeNodeProps());
                q.setIncludeEdgeProps(ir.isIncludeEdgeProps());
                var result = executor.execute(q);
                r.setGeneratedCypher(result.getGeneratedCypher());
                r.setRootNodeId(result.getRootNodeId());
                r.setNodes(result.getNodes());
                r.setEdges(result.getEdges());
                r.setExecuted(result.isExecuted());
                r.setRelations(result.getRelations());
                r.setWarnings(result.getWarnings());
                return r;
            }
        }
        Map<String, Object> params = new LinkedHashMap<>();
        String condition;
        if (m == null) {
            params.put("start", Long.valueOf(start.getNodeId()));
            condition = "id(a)=$start";
        } else {
            params.put("key", start.getInstanceKey());
            condition = "a." + esc(m.getTgKeyField()) + "=$key";
        }
        if (ir.getTarget() != null) {
            condition += " AND id(b)=$target";
            params.put("target", Long.valueOf(ir.getTarget().getNodeId()));
        }
        if (!ir.getNodeLabels().isEmpty())
            condition +=
                    " AND ("
                            + ir.getNodeLabels().stream()
                                    .map(l -> "b:" + esc(l))
                                    .collect(Collectors.joining(" OR "))
                            + ")";
        String types =
                ir.getEdgeTypes().isEmpty()
                        ? ""
                        : ":"
                                + ir.getEdgeTypes().stream()
                                        .map(TgCypherGenerator::esc)
                                        .collect(Collectors.joining("|"));
        int depth = ir.getType() == QueryType.DIRECT_RELATIONS ? 1 : ir.getDepth();
        String edge =
                ("backward".equals(ir.getDirection()) ? "<-" : "-")
                        + "["
                        + types
                        + "*1.."
                        + depth
                        + "]"
                        + ("forward".equals(ir.getDirection()) ? "->" : "-");
        String cypher =
                "MATCH p=(a"
                        + (m == null ? "" : ":" + esc(m.getTgLabel()))
                        + ")"
                        + edge
                        + "(b) WHERE "
                        + condition
                        + " RETURN p"
                        + (ir.getType() == QueryType.PATH ? " ORDER BY length(p)" : "")
                        + " LIMIT "
                        + ir.getLimit();
        r.setGeneratedCypher(cypher);
        if (!client.isEnabled()) {
            r.getWarnings().add("TuGraph 未启用，仅预览");
            return r;
        }
        var raw = client.executeCypher(ir.getGraph(), cypher, params);
        var normalizer = new TgResultNormalizer();
        var g = new RenderQueryResult();
        g.setGraph(ir.getGraph());
        for (var row : raw.rows) {
            normalizer.normalizeRow(row, g, ir.isIncludeNodeProps(), ir.isIncludeEdgeProps());
            if (ir.getType() == QueryType.PATH) {
                var one = new RenderQueryResult();
                one.setGraph(ir.getGraph());
                normalizer.normalizeRow(row, one, ir.isIncludeNodeProps(), ir.isIncludeEdgeProps());
                var p = new PathResult();
                p.setEdges(one.getEdges());
                p.setNodes(one.getNodes());
                p.setNodeIds(one.getNodes().stream().map(TgNode::getId).toList());
                p.setLength(one.getEdges().size());
                r.getPaths().add(p);
            }
        }
        if (r.getRootNodeId() == null && !g.getNodes().isEmpty())
            r.setRootNodeId(g.getNodes().get(0).getId());
        r.setNodes(g.getNodes());
        r.setEdges(g.getEdges());
        r.setExecuted(true);
        var cfg = mappings.getConfig();
        for (var om : cfg.getOntologyMappings())
            if (ir.getGraph().equals(om.getGraph()))
                for (var o : om.getObjects().values())
                    for (var node : r.getNodes())
                        if (Objects.equals(node.getLabel(), o.getTgLabel())) {
                            node.setObjectName(o.getName());
                            node.setObjectDisplayName(o.getDisplayName());
                            node.setCategory(o.getCategory());
                        }
        return r;
    }
}
