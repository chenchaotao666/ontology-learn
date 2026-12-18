package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectQueryBatchResultV2 {
    private String objectName;
    private int totalKeys;
    private int successCount;
    private int failCount;
    private int mergedNodeCount;
    private int mergedEdgeCount;
    private long elapsedMs;
    private List<Item> results = new ArrayList<>();
    private List<RenderQueryResult.TgNode> mergedNodes = new ArrayList<>();
    private List<RenderQueryResult.TgEdge> mergedEdges = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();

    @Getter
    @Setter
    public static class Item {
        private String instanceKey;
        private boolean success;
        private String error;
        private long elapsedMs;
        private int nodeCount;
        private int edgeCount;
        private String objectName;
        private ObjectQueryResultV2 result;
    }
}
