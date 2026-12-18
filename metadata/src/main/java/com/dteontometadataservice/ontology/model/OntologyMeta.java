package com.dteontometadataservice.ontology.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class OntologyMeta {
    public String name;
    public String status = "Draft";
    public String owner = "";
    public Map<String, Object> properties = new LinkedHashMap<>();

    public OntologyMeta() {}

    public OntologyMeta(String name) {
        this.name = name;
    }
}
