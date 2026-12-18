package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class FaultGraphResult {
    private String queryType;
    private String node;
    private String nodeId;
    private List<FaultGraphNode> nodes = new ArrayList<>();
    private List<FaultGraphEdge> edges = new ArrayList<>();
    private List<FaultPath> paths = new ArrayList<>();
    private int nodeCount;
    private int edgeCount;
    private int pathCount;

    @Getter
    @Setter
    public static class FaultGraphNode {
        private String id;
        private String name;
        private String displayName;
        private String source;
        private String sourceType;
        private int depth;
        private boolean root;
    }

    @Getter
    @Setter
    public static class FaultGraphEdge {
        private String from;
        private String to;
        private String label;
        private String displayName;
    }

    @Getter
    @Setter
    public static class FaultPath {
        private int index;
        private List<FaultGraphNode> nodes = new ArrayList<>();
    }
}
