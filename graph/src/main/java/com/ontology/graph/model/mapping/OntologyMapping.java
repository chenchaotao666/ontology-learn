package com.ontology.graph.model.mapping;

import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class OntologyMapping {
    private String ontologyId;
    private String ontologyName;
    private String displayName;
    private String graph;
    private Map<String, ObjectMapping> objects = new LinkedHashMap<>();
    private Map<String, RelationMapping> relations = new LinkedHashMap<>();

    public ObjectMapping findObject(String key) {
        if (key == null) return null;
        if (objects.containsKey(key)) return objects.get(key);
        return objects.values().stream()
                .filter(
                        o ->
                                key.equals(o.getId())
                                        || key.equals(o.getName())
                                        || key.equals(o.getDisplayName()))
                .findFirst()
                .orElse(null);
    }

    public RelationMapping findRelation(String key) {
        if (key == null) return null;
        return relations.values().stream()
                .filter(
                        o ->
                                key.equals(o.getId())
                                        || key.equals(o.getName())
                                        || key.equals(o.getDisplayName()))
                .findFirst()
                .orElse(null);
    }
}
