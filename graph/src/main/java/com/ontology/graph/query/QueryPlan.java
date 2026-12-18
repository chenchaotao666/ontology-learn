package com.ontology.graph.query;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class QueryPlan {
    private QueryType type;
    private StorageBackend backend;
    private String graph;
    private String strategy;
    private int estimatedFanout;
    private long estimatedResultSize = -1;
    private String note;
}
