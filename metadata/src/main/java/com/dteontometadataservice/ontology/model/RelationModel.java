package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class RelationModel {
    public String from;
    public String to;
    public String join_condition;
    public List<String> from_columns = new ArrayList<>();
    public List<String> to_columns = new ArrayList<>();
    public Map<String, Object> fields_mapping = new LinkedHashMap<>();
    public boolean is_active = true;
    public Map<String, Object> properties = new LinkedHashMap<>();
    public String name;
    public String multiplicity;
    public String join_type;
    public String link_type;
    public String displayName_CN;
    public Map<String, String> directionLabel = new LinkedHashMap<>();
    public Double confidence;
}
