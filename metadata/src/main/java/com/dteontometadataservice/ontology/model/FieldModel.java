package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class FieldModel {
    public String name;
    public String data_type;
    public boolean is_nullable;
    public String default_value;
    public Map<String, Object> properties = new LinkedHashMap<>();
    public List<String> enum_values = new ArrayList<>();
    public List<String> constraints = new ArrayList<>();
    public Map<String, Object> range_constraint = new LinkedHashMap<>();
    public String displayName;
    public String displayName_CN;
    public String description;
    public String description_CN;
    public List<String> tags = new ArrayList<>();
    public String expression;
    public Double confidence;
}
