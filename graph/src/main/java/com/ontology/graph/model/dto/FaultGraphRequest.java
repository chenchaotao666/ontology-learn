package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FaultGraphRequest {
    private String queryType;
    private String objectName;
    private String relationType;
    private Integer depth;
    private String direction;
    private String sourceObject;
    private String targetObject;
    private Integer maxDepth;
    private String labelFilter;
    private String instanceKey;
}
