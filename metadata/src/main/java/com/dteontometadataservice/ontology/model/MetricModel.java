package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class MetricModel {
    public String name;
    public String type = "MEASURE";
    public String expression;
    public String cumulative_window = "";
    public boolean grain_to_date;
    public Map<String, Object> properties = new LinkedHashMap<>();
    public List<String> dimensions = new ArrayList<>();
    public String filter = "";
    public String time_grain;
    public String displayName_CN;
    public Double confidence;
}
