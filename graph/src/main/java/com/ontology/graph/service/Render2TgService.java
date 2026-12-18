package com.ontology.graph.service;

import com.ontology.graph.model.dto.RenderQueryRequest;
import com.ontology.graph.model.dto.RenderQueryResult;
import com.ontology.graph.query.QueryParser;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class Render2TgService {
    private final TgCypherGenerator generator;
    private final TuGraphClient client;
    private final TgResultNormalizer normalizer;
    private final QueryHistoryService history;

    private RenderQueryResult render(RenderQueryRequest req, TgCypherGenerator.Translation t) {
        var r = new RenderQueryResult();
        r.setQueryName(req.getQueryName());
        r.setGraph(QueryParser.first(req.getGraph(), client.effectiveProps().getDefaultGraph()));
        r.setCypherParameters(t.params);
        r.setGeneratedCypher(t.cypher);
        return r;
    }

    public RenderQueryResult translateOnly(RenderQueryRequest req) {
        return render(req, generator.translate(req));
    }

    public RenderQueryResult query(RenderQueryRequest req) {
        long start = System.currentTimeMillis();
        var t = generator.translate(req);
        var r = render(req, t);
        try {
            if (client.isEnabled()) {
                var raw = new ArrayList<TuGraphClient.CypherResult>();
                for (var script : t.statements) {
                    var result = client.executeCypher(r.getGraph(), script, t.params);
                    raw.add(result);
                    for (var row : result.rows)
                        normalizer.normalizeRow(
                                row, r, req.isIncludeNodeProps(), req.isIncludeEdgeProps());
                }
                r.setRawResult(raw);
                r.setExecuted(true);
            } else r.getWarnings().add("TuGraph 未启用，仅预览");
            history.record(
                    req.getQueryName(),
                    r.getGraph(),
                    req,
                    t.cypher,
                    r.isExecuted() ? "SUCCESS" : "PREVIEW",
                    r.getNodes().size(),
                    r.getEdges().size(),
                    start,
                    null);
            return r;
        } catch (RuntimeException e) {
            history.record(
                    req.getQueryName(),
                    r.getGraph(),
                    req,
                    t.cypher,
                    "ERROR",
                    0,
                    0,
                    start,
                    e.getMessage());
            throw e;
        } finally {
            r.setElapsedMs(System.currentTimeMillis() - start);
        }
    }
}
