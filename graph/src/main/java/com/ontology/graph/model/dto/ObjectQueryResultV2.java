package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectQueryResultV2 {
    private String objectId;
    private String objectName;
    private String displayName;
    private String tgLabel;
    private String tgKeyField;
    private String instanceKey;
    private String rootNodeId;
    private String ontologyId;
    private String ontologyName;
    private String graph;
    private boolean executed;
    private long elapsedMs;
    private String generatedCypher;
    private Object rawResult;
    private List<ObjectQueryResult.RelationExplain> relations = new ArrayList<>();
    private List<ObjectQueryResult.FieldQueryExplain> fieldQueries = new ArrayList<>();
    private List<RenderQueryResult.TgNode> nodes = new ArrayList<>();
    private List<RenderQueryResult.TgEdge> edges = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private List<ObjectQueryResult.TraceStep> trace = new ArrayList<>();
    private String route;
}
