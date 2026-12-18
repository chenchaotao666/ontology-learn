package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class IncidentType {
    private String name;
    private String severity;
    private String category;
    @JsonProperty("common_causes")
    private List<String> commonCauses;
    private List<String> symptoms;
    @JsonProperty("escalation_policy")
    private String escalationPolicy;
    @JsonProperty("rca_template")
    private String rcaTemplate;
}
