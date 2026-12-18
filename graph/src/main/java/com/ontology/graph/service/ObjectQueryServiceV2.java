package com.ontology.graph.service;

import com.ontology.graph.config.RouterProperties;
import com.ontology.graph.model.dto.ObjectQueryBatchRequestV2;
import com.ontology.graph.model.dto.ObjectQueryBatchResultV2;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.ObjectQueryRequestV2;
import com.ontology.graph.model.dto.ObjectQueryResultV2;
import com.ontology.graph.model.dto.RenderQueryResult.TgEdge;
import com.ontology.graph.model.dto.RenderQueryResult.TgNode;
import com.ontology.graph.query.QueryParser;
import com.ontology.graph.query.SubgraphExecutor;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ObjectQueryServiceV2 {
    private final ObjectMappingService mappingService;
    private final SubgraphExecutor executor;
    private final ApiSqlScriptExecutor scriptExecutor;
    private final RouterProperties props;

    public ObjectQueryBatchResultV2 batchQueryV2(ObjectQueryBatchRequestV2 req, String site) {
        long start = System.currentTimeMillis();
        var r = new ObjectQueryBatchResultV2();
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
            var item = new ObjectQueryBatchResultV2.Item();
            String name = names.get(names.size() == 1 ? 0 : i), key = keys.get(i);
            item.setObjectName(name);
            item.setInstanceKey(key);
            long t = System.currentTimeMillis();
            try {
                var q = new ObjectQueryRequestV2();
                q.setObjectName(name);
                q.setInstanceKey(key);
                q.setGraph(req.getGraph());
                q.setPythonScriptParams(req.getPythonScriptParams());
                var result = queryV2(q, site);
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

    public ObjectQueryResultV2 queryV2(ObjectQueryRequestV2 req, String site) {
        var r = new ObjectQueryResultV2();
        var m = mappingService.findObject(req.getObjectName());
        r.setObjectName(req.getObjectName());
        r.setInstanceKey(req.getInstanceKey());
        if (!props.isApiSqlObject(req.getObjectName())) {
            var q = new ObjectQueryRequest();
            BeanUtils.copyProperties(req, q);
            BeanUtils.copyProperties(executor.execute(q), r);
            r.setRoute("CYPHER");
            return r;
        }
        long start = System.currentTimeMillis();
        r.setRoute("APISQL");
        var params = new LinkedHashMap<String, Object>();
        if (req.getPythonScriptParams() != null) params.putAll(req.getPythonScriptParams());
        if (site != null) params.put("xx-forward-site", site);
        var data = scriptExecutor.execute(req.getInstanceKey(), params);
        r.setRawResult(data);
        r.setGraph(QueryParser.first(req.getGraph(), m == null ? null : m.getGraph()));
        var node = new TgNode();
        node.setGraph(r.getGraph());
        node.setId(req.getInstanceKey());
        node.setObjectName(req.getObjectName());
        node.setLabel(m == null ? req.getObjectName() : m.getTgLabel());
        if (m != null) {
            r.setObjectId(m.getId());
            r.setTgLabel(m.getTgLabel());
            r.setDisplayName(m.getDisplayName());
            r.setTgKeyField(m.getTgKeyField());
        }
        Object entity = data.getOrDefault("entity", data);
        if (entity instanceof Map<?, ?> map) {
            Object p = map.get("properties");
            var fields = p instanceof Map<?, ?> nested ? nested : map;
            fields.forEach((k, v) -> node.getProperties().put(k.toString(), v));
            if (map.get("ref") instanceof Map<?, ?> ref && ref.get("id") != null)
                node.setId(ref.get("id").toString());
        }
        if (!req.isIncludeNodeProps()) node.getProperties().clear();
        r.setRootNodeId(node.getId());
        r.getNodes().add(node);
        r.setExecuted(true);
        r.setElapsedMs(System.currentTimeMillis() - start);
        return r;
    }
}
