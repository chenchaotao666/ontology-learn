package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class PathResult {
    private List<String> nodeIds = new ArrayList<>();
    private List<RenderQueryResult.TgNode> nodes = new ArrayList<>();
    private List<RenderQueryResult.TgEdge> edges = new ArrayList<>();
    private int length;
}
