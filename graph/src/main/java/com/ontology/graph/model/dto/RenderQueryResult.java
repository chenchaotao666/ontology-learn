package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class RenderQueryResult {
    private String queryName;
    private String graph;
    private String generatedCypher;
    private Map<String, Object> cypherParameters = new LinkedHashMap<>();
    private boolean executed;
    private long elapsedMs;
    private List<TgNode> nodes = new ArrayList<>();
    private List<TgEdge> edges = new ArrayList<>();
    private List<Map<String, Object>> ontologies = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private Object rawResult;

    @Getter
    @Setter
    public static class TgNode {
        private String id;
        private String label;
        private Map<String, Object> properties = new LinkedHashMap<>();
        private String graph;
        private String category;
        private String categoryName;
        private String objectName;
        private String objectDisplayName;
        private String resolvedEdgeType;
    }

    @Getter
    @Setter
    public static class TgEdge {
        private String id;
        private String label;
        private String source;
        private String target;
        private String direction;
        private Map<String, Object> properties = new LinkedHashMap<>();
    }
}
