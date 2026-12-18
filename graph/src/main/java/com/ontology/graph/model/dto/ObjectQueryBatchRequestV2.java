package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class ObjectQueryBatchRequestV2 {
    private List<String> objectNames = new ArrayList<>();
    private List<String> instanceKeys = new ArrayList<>();
    private String graph;
    private Map<String, Object> pythonScriptParams = new LinkedHashMap<>();
}
