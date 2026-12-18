package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class ObjectQueryRequestV2 {
    private String objectName;
    private String instanceKey;
    private String graph;
    private Integer maxDepth;
    private Integer limit;
    private boolean includeNodeProps = true;
    private boolean includeEdgeProps = true;
    private String direction;
    private Map<String, Object> pythonScriptParams = new LinkedHashMap<>();
}
