package com.ontology.graph.model.mapping;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectMapping {
    private String id;
    private String name;
    private String displayName;
    private String tgLabel;
    private String tgKeyField;
    private String category;
    private String graph;
    private List<FieldMapping> fieldMappings = new ArrayList<>();

    @Getter
    @Setter
    public static class FieldMapping {
        private String fieldName;
        private String tgProperty;
        private String expression;
        private String dataType;
    }
}
