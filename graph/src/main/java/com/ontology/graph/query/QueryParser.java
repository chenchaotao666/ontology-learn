package com.ontology.graph.query;

import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.service.ObjectMappingService;
import com.ontology.graph.service.TuGraphClient;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class QueryParser {
    private final ObjectMappingService mappingService;
    private final TuGraphClient client;

    public static int clamp(Integer n, int fallback, int max) {
        return Math.max(1, Math.min(max, n == null ? fallback : n));
    }

    public static String first(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v.trim();
        return null;
    }

    public QueryIR parse(GraphQueryRequest req) {
        var ir = new QueryIR();
        QueryType type = QueryType.from(req.getQueryType());
        if (type == null) throw new IllegalArgumentException("不支持的查询类型 " + req.getQueryType());
        ir.setType(type);
        ir.setDepth(clamp(req.getDepth(), type.defaultDepth(), 5));
        ir.setLimit(clamp(req.getLimit(), 100, 500));
        String dir = first(req.getDirection(), "both").toLowerCase(Locale.ROOT);
        ir.setDirection(Set.of("forward", "backward").contains(dir) ? dir : "both");
        ir.setIncludeEdgeProps(req.isIncludeEdgeProps());
        ir.setIncludeNodeProps(req.isIncludeNodeProps());
        var start = new NodeRef();
        ir.setStart(start);
        start.setNodeId(first(req.getSourceNodeId(), req.getNodeId()));
        start.setInstanceKey(first(req.getInstanceKey()));
        start.setObjectName(first(req.getObjectName()));
        if (type == QueryType.PATH) {
            if (start.getNodeId() == null || first(req.getTargetNodeId()) == null)
                throw new IllegalArgumentException("需要 sourceNodeId 和 targetNodeId");
            var target = new NodeRef();
            target.setNodeId(req.getTargetNodeId());
            ir.setTarget(target);
        }
        if (start.getNodeId() == null) {
            if (start.getObjectName() == null || start.getInstanceKey() == null)
                throw new IllegalArgumentException("需要 nodeId 或 objectName 和 instanceKey");
            var om = mappingService.findOntologyByObject(start.getObjectName());
            if (om == null) throw new IllegalArgumentException("没有对象映射 " + start.getObjectName());
            ir.setOntologyMapping(om);
            start.setMapping(om.findObject(start.getObjectName()));
        }
        ir.setGraph(
                first(
                        req.getGraph(),
                        start.getMapping() == null ? null : start.getMapping().getGraph(),
                        ir.getOntologyMapping() == null ? null : ir.getOntologyMapping().getGraph(),
                        client.effectiveProps().getDefaultGraph()));
        if (req.getEdgeTypes() != null)
            for (String key : req.getEdgeTypes()) {
                var r =
                        ir.getOntologyMapping() == null
                                ? null
                                : ir.getOntologyMapping().findRelation(key);
                ir.getEdgeTypes().add(r == null ? key : r.getTgEdge());
            }
        if (req.getNodeLabels() != null)
            for (String key : req.getNodeLabels()) {
                var o =
                        ir.getOntologyMapping() == null
                                ? null
                                : ir.getOntologyMapping().findObject(key);
                ir.getNodeLabels().add(o == null ? key : o.getTgLabel());
            }
        return ir;
    }
}
