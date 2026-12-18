package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class RenderQueryRequest {
    private String queryName;
    private String graph;
    private RenderNodeSpec startNode;
    private List<RenderExpansionSpec> expansions = new ArrayList<>();
    private Integer maxDepth;
    private Integer limit = 100;
    private boolean includeNodeProps = true;
    private boolean includeEdgeProps = true;

    @Getter
    @Setter
    public static class RenderNodeSpec {
        private String label;
        private String id;
        private Map<String, Object> filters = new LinkedHashMap<>();
        private String alias;
    }

    @Getter
    @Setter
    public static class RenderExpansionSpec {
        private String edgeType;
        private String direction = "OUT";
        private String targetLabel;
        private Integer minDepth = 1;
        private Integer maxDepth = 1;
        private Map<String, Object> edgeFilters = new LinkedHashMap<>();
    }
}
