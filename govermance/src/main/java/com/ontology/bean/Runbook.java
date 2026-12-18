package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Runbook extends CommonMeta {
    @JsonIgnore
    private String ontologyId;
    @JsonProperty("target_object")
    private String targetObject;
    private List<Observation> observations;
    private List<Step> steps;
    @JsonProperty("incident_types")
    private List<IncidentType> incidentTypes;
    private List<String> tools;
    private List<Knowledge> knowledge;
    private List<Automation> automations;
    @JsonProperty("ai_context")
    private AIContext aiContext;
}
