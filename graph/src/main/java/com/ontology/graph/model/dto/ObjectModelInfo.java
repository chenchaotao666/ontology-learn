package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectModelInfo {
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
    private String description;
    private String primaryKey;
    private List<FieldInfo> fields = new ArrayList<>();
    private List<String> sampleKeys = new ArrayList<>();

    @Getter
    @Setter
    public static class FieldInfo {
        private String name;
        private String displayName;
        private String dataType;
        private String semanticType;
        private String expression;
        private String dialect;
    }
}
