package com.dteontometadataservice.ontology.dao.entity;

import java.util.List;

public class RelationDO extends BaseIndexDO {
    public String name;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String version;
    public String from;
    public String to;
    public List<String> joinColumns;
    public String cardinality;
    public String relType;
    public DirectionLabel direction_label;
    public Boolean is_active;
    public AiContext ai_context;
}
