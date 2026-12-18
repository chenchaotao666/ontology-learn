package com.ontology.graph.model.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OntologyProperty {
    private String id;
    private String name;
    private String description;
    private String expression;
    private String tgProperty;
    private String dataType;
    private boolean primaryKey;
    private boolean required;
    private Object defaultValue;
}
