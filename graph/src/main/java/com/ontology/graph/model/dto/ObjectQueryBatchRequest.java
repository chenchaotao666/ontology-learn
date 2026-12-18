package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectQueryBatchRequest {
    private List<String> objectNames = new ArrayList<>();
    private List<String> instanceKeys = new ArrayList<>();
    private String graph;
}
