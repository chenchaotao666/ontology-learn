package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class ObjectModel {
    public String name;
    public String source;
    public List<String> primary_key = new ArrayList<>();
    public List<List<String>> unique_keys = new ArrayList<>();
    public String ontology;
    public String visibility = "PUBLIC";
    public String status = "Draft";
    public String source_type = "TABLE";
    public Map<String, Object> properties = new LinkedHashMap<>();
    public List<FieldModel> fields = new ArrayList<>();
    public String type;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String description_CN;
    public List<String> tags = new ArrayList<>();
    public Double confidence;
    public List<String> merged_tables = new ArrayList<>();
}
