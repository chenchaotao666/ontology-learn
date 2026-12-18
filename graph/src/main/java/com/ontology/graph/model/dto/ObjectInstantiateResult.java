package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class ObjectInstantiateResult {
    private ObjectInfo object;
    private List<FieldDef> fields = new ArrayList<>();
    private List<Instance> instances = new ArrayList<>();
    private int instanceCount;
    private int fieldCount;
    private int exprCount;
    private int okCount;
    private int failCount;
    private long elapsedMs;
    private List<String> warnings = new ArrayList<>();

    @Getter
    @Setter
    public static class ObjectInfo {
        private String objectId;
        private String objectName;
        private String displayName;
        private String category;
        private String source;
        private String sourceType;
        private String tgLabel;
        private String tgKeyField;
        private String graph;
        private String ontologyId;
        private String ontologyName;
    }

    @Getter
    @Setter
    public static class FieldDef {
        private String name;
        private String displayName;
        private String dataType;
        private String expression;
        private String dialect;
    }

    @Getter
    @Setter
    public static class Instance {
        private String key;
        private Map<String, Object> props = new LinkedHashMap<>();
        private Map<String, Object> exprFields = new LinkedHashMap<>();
        private List<String> exprErrors = new ArrayList<>();
    }
}
