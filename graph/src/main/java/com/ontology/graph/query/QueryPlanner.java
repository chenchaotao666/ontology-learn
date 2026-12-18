package com.ontology.graph.query;

import org.springframework.stereotype.Component;

@Component
public class QueryPlanner {
    public QueryPlan plan(QueryIR ir) {
        var p = new QueryPlan();
        p.setType(ir.getType());
        p.setGraph(ir.getGraph());
        p.setBackend(StorageBackend.TUGRAPH);
        p.setStrategy(
                switch (ir.getType()) {
                    case DIRECT_RELATIONS -> "ontology_skeleton";
                    case NEIGHBORS -> "single_hop";
                    case SUBGRAPH -> "variable_length";
                    case PATH -> "path_search";
                });
        int fanout = ir.getEdgeTypes().isEmpty() ? 10 : ir.getEdgeTypes().size() * 3;
        p.setEstimatedFanout(fanout);
        long size = 1;
        for (int i = 0; i < ir.getDepth() && size < 1000000; i++) size *= fanout;
        p.setEstimatedResultSize(size);
        p.setNote(p.getStrategy() + (size > 10000 ? " 预计结果较多，建议缩小范围" : ""));
        return p;
    }
}
