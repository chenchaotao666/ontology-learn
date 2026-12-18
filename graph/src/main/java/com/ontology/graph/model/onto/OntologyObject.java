package com.ontology.graph.model.onto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Getter
@Setter
public class OntologyObject {
    private String id;
    private String name;
    private String displayName;
    private String description;
    private boolean start;
    private String source;
    private String sourceType;
    private String tugraphLabel;
    private String graph;
    private String primaryKey;
    private List<OntologyField> fields = new ArrayList<>();
    private Map<String, Object> raw = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public static OntologyObject from(Map<String, Object> m) {
        var x = new OntologyObject();
        x.raw = m;
        var ext = m.get("extensions") instanceof Map<?, ?> e ? e : Map.of();
        x.id = Objects.toString(m.get("id"), null);
        x.name = Objects.toString(m.get("name"), null);
        x.displayName =
                Objects.toString(m.getOrDefault("displayName", m.get("display_name")), null);
        x.description = Objects.toString(m.get("description"), null);
        x.start =
                Boolean.parseBoolean(
                        Objects.toString(m.getOrDefault("isStart", m.get("start")), "false"));
        x.source = Objects.toString(m.get("source"), null);
        x.sourceType = Objects.toString(m.getOrDefault("sourceType", m.get("source_type")), null);
        x.tugraphLabel =
                Objects.toString(
                        Optional.ofNullable(m.getOrDefault("tugraphLabel", m.get("tugraph_label")))
                                .orElse(ext.get("tugraph_label")),
                        null);
        x.graph =
                Objects.toString(
                        Optional.ofNullable(m.get("graph")).orElse(ext.get("tugraph_graph")), null);
        x.primaryKey = Objects.toString(m.getOrDefault("primaryKey", m.get("primary_key")), null);
        if (m.get("fields") instanceof List<?> list)
            for (Object item : list)
                if (item instanceof Map)
                    x.fields.add(OntologyField.from((Map<String, Object>) item));
        if (x.sourceType != null
                && !x.sourceType.isBlank()
                && !"view".equalsIgnoreCase(x.sourceType)) x.tugraphLabel = x.sourceType;
        if (x.tugraphLabel == null || x.tugraphLabel.isBlank()) x.tugraphLabel = x.source;
        if (m.getOrDefault("primaryKey", m.get("primary_key")) instanceof List<?> keys)
            x.primaryKey = keys.isEmpty() ? null : keys.get(0).toString();
        return x;
    }

    public String display() {
        return displayName == null || displayName.isBlank() ? name : displayName;
    }

    public OntologyField field(String key) {
        return fields.stream()
                .filter(
                        f ->
                                key != null
                                        && (key.equals(f.getName())
                                                || key.equals(f.getDisplayName())))
                .findFirst()
                .orElse(null);
    }
}
