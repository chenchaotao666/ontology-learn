package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Step {
    private Integer order;
    private String title;
    private String description;
    @JsonProperty("action_ref")
    private String actionRef;
    @JsonProperty("query_ref")
    private String queryRef;
    @JsonProperty("metric_ref")
    private String metricRef;
    @JsonProperty("expected_outcome")
    private String expectedOutcome;
    private String timeout;
    @JsonProperty("on_failure")
    private String onFailure;
    @JsonProperty("is_automated")
    private Boolean isAutomated;
    private Map<String, String> tags;
    private Map<String, Object> properties;
}
