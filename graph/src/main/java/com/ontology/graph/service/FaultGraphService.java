package com.ontology.graph.service;

import com.ontology.graph.model.dto.FaultGraphRequest;
import com.ontology.graph.model.dto.FaultGraphResult;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.ObjectQueryResult;
import com.ontology.graph.model.onto.OntologyRelation;
import com.ontology.graph.query.QueryParser;
import com.ontology.graph.query.SubgraphExecutor;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FaultGraphService {
    private final OntologyModelClient client;
    private final ObjectMappingService mappings;
    private final SubgraphExecutor executor;

    public FaultGraphResult buildFaultGraphResult(String name, FaultGraphRequest req) {
        var raw =
                client.faultSubgraphQuery(
                        name,
                        req.getQueryType(),
                        req.getObjectName(),
                        req.getRelationType(),
                        QueryParser.clamp(req.getDepth(), 1, 5),
                        QueryParser.first(req.getDirection(), "both"),
                        req.getSourceObject(),
                        req.getTargetObject(),
                        QueryParser.clamp(req.getMaxDepth(), 3, 5),
                        req.getLabelFilter());
        var r = new FaultGraphResult();
        r.setQueryType(raw.getQueryType());
        r.setNode(raw.getNode());
        r.setNodeId(raw.getNodeId());
        Map<String, FaultGraphResult.FaultGraphNode> nodes = new LinkedHashMap<>();
        for (var n : raw.getNodes()) {
            var node = node(nodes, n.getId(), n.getName());
            BeanUtils.copyProperties(n, node);
            if (n.getRelationType() != null)
                add(r, raw.getNodeId(), n.getId(), n.getRelationType(), n.getRelationName());
        }
        var edges = new ArrayList<>(raw.getEdges());
        edges.addAll(raw.getRelations());
        for (var e : edges) {
            node(nodes, e.getFrom(), e.getFromName());
            node(nodes, e.getTo(), e.getToName());
            add(r, e.getFrom(), e.getTo(), e.getLinkType(), e.getDisplayName());
        }
        for (var path : raw.getPaths()) {
            var p = new FaultGraphResult.FaultPath();
            p.setIndex(r.getPaths().size());
            for (var seg : path) {
                if (p.getNodes().isEmpty())
                    p.getNodes().add(node(nodes, seg.getFrom(), seg.getFromName()));
                p.getNodes().add(node(nodes, seg.getTo(), seg.getToName()));
                add(r, seg.getFrom(), seg.getTo(), "path", "path");
            }
            r.getPaths().add(p);
        }
        r.getNodes().addAll(nodes.values());
        r.setNodeCount(nodes.size());
        r.setEdgeCount(r.getEdges().size());
        r.setPathCount(r.getPaths().size());
        return r;
    }

    private FaultGraphResult.FaultGraphNode node(
            Map<String, FaultGraphResult.FaultGraphNode> nodes, String id, String name) {
        return nodes.computeIfAbsent(
                id,
                k -> {
                    var n = new FaultGraphResult.FaultGraphNode();
                    n.setId(k);
                    n.setName(name);
                    n.setDisplayName(name);
                    return n;
                });
    }

    private void add(FaultGraphResult r, String from, String to, String label, String display) {
        if (r.getEdges().stream()
                .anyMatch(
                        e ->
                                Objects.equals(e.getFrom(), from)
                                        && Objects.equals(e.getTo(), to)
                                        && Objects.equals(e.getLabel(), label))) return;
        var e = new FaultGraphResult.FaultGraphEdge();
        e.setFrom(from);
        e.setTo(to);
        e.setLabel(label);
        e.setDisplayName(display);
        r.getEdges().add(e);
    }

    public ObjectQueryResult instantiate(String name, FaultGraphRequest req, String instanceKey) {
        var q = new ObjectQueryRequest();
        q.setObjectName(QueryParser.first(req.getObjectName(), req.getSourceObject()));
        q.setInstanceKey(QueryParser.first(instanceKey, req.getInstanceKey()));
        q.setDirection(req.getDirection());
        q.setMaxDepth(QueryParser.clamp(req.getDepth(), 1, 5));
        var om = mappings.findOntologyByObject(q.getObjectName());
        if (om == null || q.getInstanceKey() == null)
            throw new IllegalArgumentException("缺少映射或实例键");
        var f = buildFaultGraphResult(QueryParser.first(name, om.getOntologyName()), req);
        Map<String, String> names = new HashMap<>();
        for (var node : f.getNodes()) names.put(node.getId(), node.getName());
        List<OntologyRelation> rels = new ArrayList<>();
        for (var edge : f.getEdges()) {
            var rel = new OntologyRelation();
            rel.setFrom(names.getOrDefault(edge.getFrom(), edge.getFrom()));
            rel.setTo(names.getOrDefault(edge.getTo(), edge.getTo()));
            rel.setName(edge.getLabel());
            rel.setDisplayName(edge.getDisplayName());
            rels.add(rel);
        }
        return executor.executeWithSkeleton(q, om, rels);
    }
}
