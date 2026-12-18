package com.ontology.graph.model.onto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Getter
@Setter
public class OntologyInfo {
    private String id;
    private String name;
    private String displayName;
    private String description;
    private String launchStage;
    private List<String> tags = new ArrayList<>();
    private Map<String, Object> raw = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public static OntologyInfo from(Map<String, Object> m) {
        var x = new OntologyInfo();
        x.raw = m;
        x.id = Objects.toString(m.get("id"), null);
        x.name = Objects.toString(m.get("name"), null);
        x.displayName =
                Objects.toString(m.getOrDefault("displayName", m.get("display_name")), null);
        x.description = Objects.toString(m.get("description"), null);
        x.launchStage =
                Objects.toString(m.getOrDefault("launchStage", m.get("launch_stage")), null);
        x.tags = OntologyInfo.strList(m.get("tags"));
        return x;
    }

    public String display() {
        return displayName == null || displayName.isBlank() ? name : displayName;
    }

    public static List<String> strList(Object o) {
        if (o instanceof Collection<?> c) return c.stream().map(String::valueOf).toList();
        return o == null ? List.of() : List.of(o.toString());
    }
}
