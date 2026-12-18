package com.ontology.graph.model.mapping;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RelationMapping {
    private String id;
    private String name;
    private String displayName;
    private String tgEdge;
    private String path;
    private Integer depth;
    private String direction;
}
