package com.dteontometadataservice.ontology.dao.entity;

import java.util.List;

public class ValueTypeDO extends BaseIndexDO {
    public String name;
    public String description;
    public String description_CN;
    public String data_type;
    public Boolean is_nullable;
    public List<String> constraints;
    public RangeConstraint range_constraint;
}
