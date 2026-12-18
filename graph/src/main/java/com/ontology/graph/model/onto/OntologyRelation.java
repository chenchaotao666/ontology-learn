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
public class OntologyRelation {
    private String id;
    private String name;
    private String displayName;
    private String description;
    private String from;
    private String to;
    private List<String> fromColumns = new ArrayList<>();
    private List<String> toColumns = new ArrayList<>();
    private String tugraphEdge;
    private String linkType;
    private String multiplicity;
    private Map<String, Object> raw = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public static OntologyRelation from(Map<String, Object> m) {
        var x = new OntologyRelation();
        x.raw = m;
        var ext = m.get("extensions") instanceof Map<?, ?> e ? e : Map.of();
        x.id = Objects.toString(m.get("id"), null);
        x.name = Objects.toString(m.get("name"), null);
        x.displayName =
                Objects.toString(m.getOrDefault("displayName", m.get("display_name")), null);
        x.description = Objects.toString(m.get("description"), null);
        x.from = Objects.toString(m.get("from"), null);
        x.to = Objects.toString(m.get("to"), null);
        x.fromColumns = OntologyInfo.strList(m.getOrDefault("fromColumns", m.get("from_columns")));
        x.toColumns = OntologyInfo.strList(m.getOrDefault("toColumns", m.get("to_columns")));
        x.tugraphEdge =
                Objects.toString(
                        Optional.ofNullable(m.getOrDefault("tugraphEdge", m.get("tugraph_edge")))
                                .orElse(ext.get("tugraph_edge")),
                        null);
        x.linkType = Objects.toString(m.getOrDefault("linkType", m.get("link_type")), null);
        x.multiplicity = Objects.toString(m.get("multiplicity"), null);
        return x;
    }

    public String display() {
        return displayName == null || displayName.isBlank() ? name : displayName;
    }

    public boolean involves(String id) {
        return id != null && (isSource(id) || Objects.equals(to, id));
    }

    public boolean isSource(String id) {
        return id != null && Objects.equals(from, id);
    }
}
