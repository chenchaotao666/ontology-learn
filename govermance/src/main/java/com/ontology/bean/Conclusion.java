package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Conclusion {
    @JsonProperty("display_name")
    private String displayName;
    @JsonProperty("short_description")
    private String shortDescription;
    @JsonProperty("condition_type")
    private String conditionType;
    private String condition;
    private String severity;
    private String group;
    private Map<String, String> tags;
    private Map<String, Object> properties;
}
