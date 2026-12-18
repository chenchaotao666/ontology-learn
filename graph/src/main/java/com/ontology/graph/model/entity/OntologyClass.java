package com.ontology.graph.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class OntologyClass {
    private String id;
    private String name;
    private String description;
    private String tgLabel;
    private String tgType = "VERTEX";
    private String sourceClassId;
    private String targetClassId;
    private String sourceRefField;
    private String targetRefField;
    private List<OntologyProperty> properties = new ArrayList<>();
    private long createTime;
    private long updateTime;
}
