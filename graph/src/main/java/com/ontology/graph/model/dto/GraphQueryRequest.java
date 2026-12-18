package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class GraphQueryRequest {
    private String queryType;
    private String graph;
    private String nodeId;
    private String sourceNodeId;
    private String targetNodeId;
    private String objectName;
    private String instanceKey;
    private Integer depth;
    private String direction;
    private List<String> edgeTypes = new ArrayList<>();
    private List<String> nodeLabels = new ArrayList<>();
    private Integer limit;
    private boolean includeNodeProps = true;
    private boolean includeEdgeProps = true;
}
