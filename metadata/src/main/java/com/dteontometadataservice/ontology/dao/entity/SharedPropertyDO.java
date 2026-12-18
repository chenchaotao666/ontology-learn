package com.dteontometadataservice.ontology.dao.entity;

import java.util.List;

public class SharedPropertyDO extends BaseIndexDO {
    public String name;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String role;
    public String data_type;
    public Boolean is_nullable;
    public List<String> constraints;
    public RangeConstraint range_constraint;
    public String refValueTypeName;
    public AiContext ai_context;
}
