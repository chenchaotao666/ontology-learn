package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Automation {
    private String name;
    @JsonProperty("display_name")
    private String displayName;
    private String description;
    @JsonProperty("trigger_type")
    private String triggerType;
    @JsonProperty("event_source")
    private String eventSource;
    @JsonProperty("event_filter")
    private String eventFilter;
    @JsonProperty("automation_type")
    private String automationType;
    @JsonProperty("schedule_cron")
    private String scheduleCron;
    @JsonProperty("alert_filter")
    private String alertFilter;
    @JsonProperty("action_ref")
    private String actionRef;
    private Map<String, Object> parameters;
    private Boolean enabled;
}
