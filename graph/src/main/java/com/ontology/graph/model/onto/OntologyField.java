package com.ontology.graph.model.onto;

import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Getter
@Setter
public class OntologyField {
    private String name;
    private String displayName;
    private String dataType;
    private String semanticType;
    private String expression;
    private String defaultValue;
    private boolean nullable = true;
    private String description;
    private Map<String, Object> raw = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    public static OntologyField from(Map<String, Object> m) {
        var x = new OntologyField();
        x.raw = m;
        x.name = Objects.toString(m.get("name"), null);
        x.displayName =
                Objects.toString(m.getOrDefault("displayName", m.get("display_name")), null);
        x.dataType = Objects.toString(m.getOrDefault("dataType", m.get("data_type")), null);
        x.semanticType =
                Objects.toString(m.getOrDefault("semanticType", m.get("semantic_type")), null);
        x.expression = Objects.toString(m.get("expression"), null);
        x.defaultValue =
                Objects.toString(m.getOrDefault("defaultValue", m.get("default_value")), null);
        x.nullable = Boolean.parseBoolean(Objects.toString(m.get("nullable"), "true"));
        x.description = Objects.toString(m.get("description"), null);
        return x;
    }

    public String display() {
        return displayName == null || displayName.isBlank() ? name : displayName;
    }
}
