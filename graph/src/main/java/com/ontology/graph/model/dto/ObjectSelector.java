package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectSelector {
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
    private List<String> sampleKeys = new ArrayList<>();
    private List<FieldInfo> fields = new ArrayList<>();

    @Getter
    @Setter
    public static class FieldInfo {
        private String name;
        private String displayName;
        private String dataType;
        private String semanticType;
        private String expression;
        private String description;
    }
}
