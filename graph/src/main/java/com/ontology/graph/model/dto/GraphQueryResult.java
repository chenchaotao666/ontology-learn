package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class GraphQueryResult {
    private String queryType;
    private String graph;
    private boolean executed;
    private long elapsedMs;
    private String generatedCypher;
    private String planNote;
    private String rootNodeId;
    private List<RenderQueryResult.TgNode> nodes = new ArrayList<>();
    private List<RenderQueryResult.TgEdge> edges = new ArrayList<>();
    private List<PathResult> paths = new ArrayList<>();
    private List<ObjectQueryResult.RelationExplain> relations = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private String objectName;
    private String objectDisplayName;
    private String tgLabel;
    private String tgKeyField;
    private String instanceKey;
}
