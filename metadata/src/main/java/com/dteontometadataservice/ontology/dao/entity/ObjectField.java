package com.dteontometadataservice.ontology.dao.entity;

import java.util.List;

public class ObjectField {
    public String name;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String role;
    public String data_type;
    public Boolean is_nullable;
    public List<String> constraints;
    public List<String> enum_values;
    public String sharedPropertyName;
    public String refValueTypeName;
}
