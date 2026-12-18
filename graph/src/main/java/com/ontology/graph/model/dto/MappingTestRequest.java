package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class MappingTestRequest {
    private String ontologyClassId;
    private Map<String, Object> sourceData = new LinkedHashMap<>();
    private String mode = "PREVIEW";
    private String graph;
}
