package com.ontology.graph.service;

import com.ontology.graph.config.TuGraphProperties;
import com.ontology.graph.model.entity.TgConnectionConfig;
import com.ontology.graph.storage.TtlCache;

import jakarta.annotation.PreDestroy;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import org.neo4j.driver.*;
import org.neo4j.driver.types.*;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class TuGraphClient {
    private final TuGraphProperties properties;
    private volatile TgConnectionConfig dynamicConfig;
    private Driver driver;
    private final TtlCache<String, Set<String>> edgeCache = new TtlCache<>(60000);

    public TgConnectionConfig effectiveProps() {
        if (dynamicConfig != null) return dynamicConfig;
        var c = new TgConnectionConfig();
        BeanUtils.copyProperties(properties, c);
        return c;
    }

    public boolean isEnabled() {
        return effectiveProps().isEnabled();
    }

    public synchronized void setDynamicConfig(TgConnectionConfig c) {
        close();
        dynamicConfig = c;
        edgeCache.clear();
    }

    public String boltUri() {
        String url = effectiveProps().getBaseUrl();
        if (url.startsWith("bolt")) return url;
        var uri = URI.create(url);
        return "bolt://" + uri.getHost() + ":7687";
    }

    private synchronized Driver driver() {
        if (!isEnabled()) throw new IllegalStateException("TuGraph 未启用");
        if (driver == null) {
            var p = effectiveProps();
            var config =
                    Config.builder()
                            .withConnectionTimeout(p.getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                            .withConnectionAcquisitionTimeout(
                                    p.getReadTimeoutMs(), TimeUnit.MILLISECONDS)
                            .build();
            driver =
                    GraphDatabase.driver(
                            boltUri(), AuthTokens.basic(p.getUsername(), p.getPassword()), config);
        }
        return driver;
    }

    @PreDestroy
    public synchronized void close() {
        if (driver != null) {
            driver.close();
            driver = null;
        }
    }

    @Getter
    public static class CypherResult {
        public double elapsed;
        public List<String> columns = new ArrayList<>();
        public List<List<Object>> rows = new ArrayList<>();

        public List<Map<String, Object>> maps() {
            List<Map<String, Object>> out = new ArrayList<>();
            for (var row : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                for (int i = 0; i < columns.size(); i++)
                    item.put(columns.get(i), i < row.size() ? row.get(i) : null);
                out.add(item);
            }
            return out;
        }
    }

    public CypherResult executeCypher(String graph, String script, Map<String, Object> params) {
        var r = new CypherResult();
        long t = System.currentTimeMillis();
        String db = graph == null || graph.isBlank() ? effectiveProps().getDefaultGraph() : graph;
        try (var session = driver().session(SessionConfig.forDatabase(db))) {
            var result = session.run(script, params == null ? Map.of() : params);
            r.columns.addAll(result.keys());
            while (result.hasNext()) {
                var rec = result.next();
                List<Object> row = new ArrayList<>();
                for (String col : r.columns) row.add(toPlain(rec.get(col).asObject()));
                r.rows.add(row);
            }
        }
        r.elapsed = (System.currentTimeMillis() - t) / 1000.0;
        return r;
    }

    @SuppressWarnings("deprecation")
    private Object toPlain(Object v) {
        if (v instanceof Node n)
            return Map.of(
                    "identity",
                    n.id(),
                    "label",
                    n.labels().iterator().hasNext() ? n.labels().iterator().next() : "",
                    "properties",
                    toPlain(n.asMap()));
        if (v instanceof Relationship r)
            return Map.of(
                    "identity",
                    r.id(),
                    "label",
                    r.type(),
                    "src",
                    r.startNodeId(),
                    "dst",
                    r.endNodeId(),
                    "forward",
                    true,
                    "properties",
                    toPlain(r.asMap()));
        if (v instanceof Path p) {
            List<Object> path = new ArrayList<>();
            path.add(toPlain(p.start()));
            for (var seg : p) {
                path.add(toPlain(seg.relationship()));
                path.add(toPlain(seg.end()));
            }
            return path;
        }
        if (v instanceof org.neo4j.driver.Value value) return toPlain(value.asObject());
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            m.forEach((k, x) -> out.put(k.toString(), toPlain(x)));
            return out;
        }
        if (v instanceof List<?> l) return l.stream().map(this::toPlain).toList();
        return v;
    }

    public List<Map<String, Object>> listGraphs() {
        return executeCypher(null, "CALL dbms.graph.listGraphs()", null).maps();
    }

    private List<String> labels(String graph, String script) {
        return executeCypher(graph, script, null).rows.stream()
                .filter(r -> !r.isEmpty())
                .map(r -> String.valueOf(r.get(0)))
                .toList();
    }

    public List<String> listVertexLabels(String graph) {
        return labels(graph, "CALL db.vertexLabels()");
    }

    public List<String> listEdgeLabels(String graph) {
        return labels(graph, "CALL db.edgeLabels()");
    }

    public Set<String> edgeLabelSet(String graph) {
        String g = graph == null ? effectiveProps().getDefaultGraph() : graph;
        return edgeCache.getOrLoad(g, () -> new HashSet<>(listEdgeLabels(g)));
    }

    public Map<String, Object> testConnection() {
        long t = System.currentTimeMillis();
        String graph = effectiveProps().getDefaultGraph();
        var labels = listVertexLabels(graph);
        return Map.of(
                "connected",
                true,
                "baseUrl",
                boltUri(),
                "username",
                effectiveProps().getUsername(),
                "graph",
                graph,
                "vertexLabelCount",
                labels.size(),
                "vertexLabels",
                labels,
                "elapsedMs",
                System.currentTimeMillis() - t);
    }
}
