package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ObjectQueryRequest {
    private String objectName;
    private String instanceKey;
    private String graph;
    private Integer maxDepth;
    private Integer limit;
    private boolean includeNodeProps = true;
    private boolean includeEdgeProps = true;
    private String direction;
}
