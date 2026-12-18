package com.ontology.graph.query;

import com.ontology.graph.model.mapping.ObjectMapping;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NodeRef {
    private String nodeId;
    private String objectName;
    private String instanceKey;
    private ObjectMapping mapping;
}
