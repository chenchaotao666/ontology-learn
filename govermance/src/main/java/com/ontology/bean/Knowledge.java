package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Knowledge {
    private String name;
    @JsonProperty("display_name")
    private String displayName;
    @JsonProperty("short_description")
    private String shortDescription;
    @JsonProperty("content_type")
    private String contentType;
    private String content;
    @JsonProperty("apply_policy")
    private String applyPolicy;
    private Integer priority;
    private Map<String, String> tags;
    private String updatedAt;
}
