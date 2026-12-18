package com.dteontometadataservice.ontology.dao.entity;

import java.util.List;
import java.util.Map;

public class MetricDO extends BaseIndexDO {
    public String name;
    public String displayName;
    public String displayName_CN;
    public String description;
    public String version;
    public String type;
    public Map<String, Object> type_params;
    public String expression;
    public String filter;
    public String time_grain;
    public List<String> dimensions;
    public AiContext ai_context;
}
