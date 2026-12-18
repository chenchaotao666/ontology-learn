package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ontology.graph.model.entity.QueryHistory;
import com.ontology.graph.storage.JsonFileStore;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QueryHistoryService {
    private static final String FILE = "history.json";
    private static final int MAX_KEEP = 200;
    private final JsonFileStore store;

    public synchronized void add(QueryHistory h) {
        var list = listAll();
        list.add(h);
        list.sort(Comparator.comparingLong(QueryHistory::getQueryTime).reversed());
        store.write(FILE, list.subList(0, Math.min(MAX_KEEP, list.size())));
    }

    public List<QueryHistory> listAll() {
        List<QueryHistory> list = store.read(FILE, new TypeReference<>() {}, new ArrayList<>());
        list.sort(Comparator.comparingLong(QueryHistory::getQueryTime).reversed());
        return list;
    }

    public synchronized void clear() {
        store.write(FILE, List.of());
    }

    public List<QueryHistory> recent(int limit) {
        var l = listAll();
        return limit <= 0 || limit >= l.size() ? l : new ArrayList<>(l.subList(0, limit));
    }

    public void record(
            String name,
            String graph,
            Object req,
            String script,
            String status,
            int nodes,
            int edges,
            long start,
            String error) {
        var h = new QueryHistory();
        h.setId(UUID.randomUUID().toString());
        h.setQueryName(name);
        h.setGraph(graph);
        h.setQueryTime(start);
        h.setGeneratedCypher(script);
        h.setStatus(status);
        h.setNodeCount(nodes);
        h.setEdgeCount(edges);
        h.setElapsedMs(System.currentTimeMillis() - start);
        h.setErrorMessage(error);
        h.setRequestJson(new ObjectMapper().valueToTree(req).toString());
        add(h);
    }
}
