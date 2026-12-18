package com.ontology.graph.model.mapping;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ObjectMappingConfig {
    private List<OntologyMapping> ontologyMappings = new ArrayList<>();

    public OntologyMapping findOntologyByObject(String key) {
        return ontologyMappings.stream()
                .filter(o -> o.findObject(key) != null)
                .findFirst()
                .orElse(null);
    }

    public ObjectMapping findObject(String key) {
        var om = findOntologyByObject(key);
        return om == null ? null : om.findObject(key);
    }
}
