package com.dteontometadataservice.ontology.dao.entity;

import java.util.List;
import java.util.Map;

public class ObjectDO extends BaseIndexDO {
    public String name;
    public String aliasName;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String description_CN;
    public Map<String, Object> tags;
    public String version;
    public AiContext ai_context;
    public String ontology;
    public String visibility;
    public String status;
    public String source;
    public String sourceType;
    public String primaryKey;
    public List<String> uniqueKeys;
    public String type;
    public List<ObjectField> fields;
}
