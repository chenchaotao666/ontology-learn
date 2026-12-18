package com.ontology.graph.model.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class QueryHistory {
    private String id;
    private String queryName;
    private String graph;
    private String requestJson;
    private String generatedCypher;
    private String status;
    private Integer nodeCount;
    private Integer edgeCount;
    private Long elapsedMs;
    private String errorMessage;
    private long queryTime;
}
