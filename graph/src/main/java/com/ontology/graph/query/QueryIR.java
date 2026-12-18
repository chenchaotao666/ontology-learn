package com.ontology.graph.query;

import com.ontology.graph.model.mapping.OntologyMapping;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class QueryIR {
    private QueryType type;
    private String graph;
    private NodeRef start;
    private NodeRef target;
    private int depth;
    private String direction;
    private List<String> edgeTypes = new ArrayList<>();
    private List<String> nodeLabels = new ArrayList<>();
    private int limit;
    private boolean includeNodeProps;
    private boolean includeEdgeProps;
    private OntologyMapping ontologyMapping;
}
