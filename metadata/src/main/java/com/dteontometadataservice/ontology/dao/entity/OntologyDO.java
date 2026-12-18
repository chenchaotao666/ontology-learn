package com.dteontometadataservice.ontology.dao.entity;

import java.util.Map;

public class OntologyDO extends BaseIndexDO {
    public String name;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String description_CN;
    public Map<String, Object> tags;
    public String domain;
    public String scope;
    public Map<String, Object> properties;
    public Retention retention;
    public AiContext ai_context;
    public String status;
    public String owner;
    public String version;
    public String pkgId;
    public String modelHash;
    public Integer totalCount;
    public String createTime;
    public String updateTime;
}
