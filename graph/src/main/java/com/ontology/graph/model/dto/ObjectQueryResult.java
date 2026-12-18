package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class ObjectQueryResult {
    private String objectId;
    private String objectName;
    private String displayName;
    private String tgLabel;
    private String tgKeyField;
    private String instanceKey;
    private String rootNodeId;
    private String ontologyId;
    private String ontologyName;
    private String graph;
    private boolean executed;
    private long elapsedMs;
    private String generatedCypher;
    private Object rawResult;
    private List<ObjectQueryResult.RelationExplain> relations = new ArrayList<>();
    private List<ObjectQueryResult.FieldQueryExplain> fieldQueries = new ArrayList<>();
    private List<RenderQueryResult.TgNode> nodes = new ArrayList<>();
    private List<RenderQueryResult.TgEdge> edges = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private List<ObjectQueryResult.TraceStep> trace = new ArrayList<>();

    @Getter
    @Setter
    public static class FieldQueryExplain {
        private String fieldName;
        private String fieldDisplayName;
        private String dataType;
        private String expression;
        private String substitutedCypher;
        private boolean executed;
        private List<Map<String, Object>> rows = new ArrayList<>();
        private String error;
    }

    @Getter
    @Setter
    public static class RelationExplain {
        private String relationName;
        private String relationDisplayName;
        private String linkType;
        private String direction;
        private String tgEdge;
        private String path;
        private String targetObjectName;
        private String targetDisplayName;
        private String targetTgLabel;
        private String joinColumns;
    }

    @Getter
    @Setter
    public static class TraceStep {
        private int seq;
        private String name;
        private String status;
        private long elapsedMs;
        private Map<String, Object> detail = new LinkedHashMap<>();
        private String note;

        public TraceStep() {}

        public TraceStep(int seq, String name, String status, long elapsedMs) {
            this.seq = seq;
            this.name = name;
            this.status = status;
            this.elapsedMs = elapsedMs;
        }
    }
}
