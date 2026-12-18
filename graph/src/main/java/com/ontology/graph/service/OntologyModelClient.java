package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ontology.graph.config.OntologyDemoProperties;
import com.ontology.graph.model.onto.OntologyInfo;
import com.ontology.graph.model.onto.OntologyObject;
import com.ontology.graph.model.onto.OntologyRelation;
import com.ontology.graph.storage.TtlCache;

import lombok.Getter;
import lombok.Setter;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class OntologyModelClient {
    private final RestTemplate restTemplate;
    private final ObjectMapper mapper;
    private final OntologyDemoProperties properties;
    private final TtlCache<String, List<OntologyInfo>> ontologiesCache;
    private final TtlCache<String, List<OntologyObject>> objectsCache;
    private final TtlCache<String, List<OntologyRelation>> relationsCache;

    public OntologyModelClient(
            RestTemplate rest, ObjectMapper mapper, OntologyDemoProperties properties) {
        this.restTemplate = rest;
        this.mapper = mapper.copy().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        this.properties = properties;
        long ttl = properties.getCacheTtlMs();
        ontologiesCache = new TtlCache<>(ttl);
        objectsCache = new TtlCache<>(ttl);
        relationsCache = new TtlCache<>(ttl);
    }

    public void clearCache() {
        ontologiesCache.clear();
        objectsCache.clear();
        relationsCache.clear();
    }

    public boolean configured() {
        return !properties.getBaseUrl().isBlank();
    }

    private JsonNode post(String path, String name, Object body) {
        if (!configured()) throw new IllegalStateException("未配置 ontology-demo.base-url");
        var builder =
                UriComponentsBuilder.fromUriString(
                        properties.getBaseUrl().replaceAll("/+$", "")
                                + properties.getApiPrefix()
                                + path);
        if (name != null) builder.queryParam("ontologyName", name);
        JsonNode root =
                restTemplate.postForObject(builder.build().encode().toUri(), body, JsonNode.class);
        if (root == null
                || (!root.path("success").asBoolean() && root.path("code").asInt(200) != 200)
                || root.has("success") && !root.path("success").asBoolean())
            throw new IllegalStateException(String.valueOf(root));
        return root.has("data") ? root.get("data") : root;
    }

    private Map<String, Object> map(JsonNode item) {
        return mapper.convertValue(item, new TypeReference<>() {});
    }

    private <T> List<T> load(
            String path, String name, java.util.function.Function<Map<String, Object>, T> parse) {
        List<T> out = new ArrayList<>();
        for (int page = 1; page <= 50; page++) {
            Map<String, String> body = new LinkedHashMap<>();
            body.put("page", String.valueOf(page));
            body.put("pageSize", String.valueOf(properties.getPageSize()));
            if (name != null) body.put("ontologyName", name);
            var data = post(path, null, body);
            var items = data.isArray() ? data : data.path("items");
            for (var item : items) out.add(parse.apply(map(item)));
            if (items.isEmpty() || items.size() < properties.getPageSize()) break;
        }
        return out;
    }

    public List<OntologyInfo> listOntologies() {
        return ontologiesCache.getOrLoad(
                "__all__", () -> load("/ontologies/list", null, OntologyInfo::from));
    }

    public List<OntologyObject> listObjects(String id) {
        return objectsCache.getOrLoad(
                id, () -> load("/ontologies/objects/list", id, OntologyObject::from));
    }

    public List<OntologyRelation> listRelations(String id) {
        return relationsCache.getOrLoad(
                id, () -> load("/ontologies/relations/list", id, OntologyRelation::from));
    }

    public GraphDataResult graphData(
            String ontologyId, String objectName, int depth, String direction, String filterType) {
        var data =
                post(
                        "/ontologies/graph-data",
                        ontologyId,
                        Map.of(
                                "nodeType",
                                "object",
                                "nodeName",
                                objectName,
                                "depth",
                                Math.max(1, Math.min(5, depth)),
                                "direction",
                                Objects.requireNonNullElse(direction, "both"),
                                "filterType",
                                Objects.requireNonNullElse(filterType, "object")));
        var r = new GraphDataResult();
        r.startNodeId = data.path("startNodeId").asText(null);
        for (var n : data.path("objects")) r.objects.add(OntologyObject.from(map(n)));
        for (var n : data.path("graphNodes")) r.graphNodeIds.add(n.path("id").asText());
        for (var n : data.path("relations")) r.relations.add(map(n));
        for (var n : data.path("edges")) r.edges.add(map(n));
        return r;
    }

    public ExploreResult relationExplore(String id, String name, int depth) {
        return relationExplore(id, name, depth, "both");
    }

    public ExploreResult relationExplore(String id, String name, int depth, String direction) {
        var g = graphData(id, name, depth, direction, "object");
        var r = new ExploreResult();
        r.objects.addAll(g.objects);
        for (var o : r.objects) o.setStart(Objects.equals(o.getId(), g.startNodeId));
        var names = new HashMap<Object, Object>();
        for (var rel : g.relations) names.put(rel.get("id"), rel.get("name"));
        for (var m : g.edges.isEmpty() ? g.relations : g.edges) {
            var rel = OntologyRelation.from(m);
            if (rel.getTugraphEdge() == null)
                rel.setTugraphEdge(Objects.toString(names.get(m.get("relationId")), rel.getName()));
            r.relations.add(rel);
        }
        r.totalNodeCount = r.objects.size();
        r.totalEdgeCount = r.relations.size();
        r.maxDepth = depth;
        return r;
    }

    public FaultSubgraphResult faultSubgraphQuery(
            String id,
            String queryType,
            String node,
            String relationType,
            int depth,
            String direction,
            String sourceNode,
            String targetNode,
            int maxDepth,
            String labelFilter) {
        String type = Objects.requireNonNullElse(queryType, "subgraph");
        Map<String, Object> body = new LinkedHashMap<>();
        switch (type) {
            case "direct-relations" -> {
                body.put("node", node);
                body.put("relationType", relationType);
            }
            case "path-find" -> {
                body.put("sourceNode", sourceNode);
                body.put("targetNode", targetNode);
                body.put("maxDepth", maxDepth);
            }
            case "neighbors" -> {
                body.put("node", node);
                body.put("depth", depth);
                body.put("labelFilter", labelFilter);
            }
            case "subgraph" -> {
                body.put("node", node);
                body.put("depth", depth);
                body.put("direction", direction);
            }
            default -> throw new IllegalArgumentException(type);
        }
        body.values().removeIf(Objects::isNull);
        var data = post("/ontologies/fault-subgraph/" + type, id, body);
        var r = mapper.convertValue(data, FaultSubgraphResult.class);
        r.queryType = type;
        for (var n : data.path("neighbors")) r.nodes.add(mapper.convertValue(n, FaultNode.class));
        for (String key : List.of("outRelations", "inRelations"))
            for (var e : data.path(key)) r.relations.add(mapper.convertValue(e, FaultEdge.class));
        return r;
    }

    @Getter
    @Setter
    public static class GraphDataResult {
        private String startNodeId;
        private List<OntologyObject> objects = new ArrayList<>();
        private List<Map<String, Object>> relations = new ArrayList<>();
        private List<Map<String, Object>> edges = new ArrayList<>();
        private List<String> graphNodeIds = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class ExploreResult {
        private List<OntologyObject> objects = new ArrayList<>();
        private List<OntologyRelation> relations = new ArrayList<>();
        private int totalNodeCount;
        private int totalEdgeCount;
        private int maxDepth;
    }

    @Getter
    @Setter
    public static class FaultSubgraphResult {
        private String queryType;
        private String node;
        private String nodeId;
        private List<FaultNode> nodes = new ArrayList<>();
        private List<FaultEdge> edges = new ArrayList<>();
        private List<FaultEdge> relations = new ArrayList<>();
        private List<List<FaultPathSeg>> paths = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class FaultNode {
        private String id;
        private String name;
        private String displayName;
        private String type;
        private String source;
        private String sourceType;
        private int depth;
        private boolean root;
        private String relationType;
        private String relationName;
    }

    @Getter
    @Setter
    public static class FaultEdge {
        private String id;
        private String linkType;
        private String displayName;
        private String from;
        private String fromName;
        private String to;
        private String toName;
    }

    @Getter
    @Setter
    public static class FaultPathSeg {
        private String from;
        private String fromName;
        private String to;
        private String toName;
    }
}
