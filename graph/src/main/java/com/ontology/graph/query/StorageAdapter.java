package com.ontology.graph.query;

import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.model.dto.GraphQueryResult;

public interface StorageAdapter {
    boolean supports(StorageBackend backend);

    GraphQueryResult execute(GraphQueryRequest req, QueryIR ir, QueryPlan plan);
}
