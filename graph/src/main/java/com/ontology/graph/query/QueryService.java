package com.ontology.graph.query;

import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.model.dto.GraphQueryResult;
import com.ontology.graph.service.QueryHistoryService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class QueryService {
    private final QueryParser parser;
    private final QueryPlanner planner;
    private final List<StorageAdapter> adapters;
    private final QueryHistoryService history;

    public GraphQueryResult execute(GraphQueryRequest req) {
        long start = System.currentTimeMillis();
        var ir = parser.parse(req);
        var plan = planner.plan(ir);
        try {
            var adapter =
                    adapters.stream()
                            .filter(a -> a.supports(plan.getBackend()))
                            .findFirst()
                            .orElseThrow();
            var r = adapter.execute(req, ir, plan);
            r.setPlanNote(plan.getNote());
            r.setElapsedMs(System.currentTimeMillis() - start);
            history.record(
                    r.getQueryType(),
                    r.getGraph(),
                    req,
                    r.getGeneratedCypher(),
                    r.isExecuted() ? "SUCCESS" : "PREVIEW",
                    r.getNodes().size(),
                    r.getEdges().size(),
                    start,
                    null);
            return r;
        } catch (RuntimeException ex) {
            history.record(
                    ir.getType().code(),
                    ir.getGraph(),
                    req,
                    null,
                    "ERROR",
                    0,
                    0,
                    start,
                    ex.getMessage());
            throw ex;
        }
    }

    public Map<String, Object> meta() {
        return Map.of(
                "queryTypes",
                Arrays.stream(QueryType.values())
                        .map(t -> Map.of("code", t.code(), "defaultDepth", t.defaultDepth()))
                        .toList(),
                "backends",
                StorageBackend.values(),
                "maxDepth",
                5,
                "maxLimit",
                500);
    }
}
