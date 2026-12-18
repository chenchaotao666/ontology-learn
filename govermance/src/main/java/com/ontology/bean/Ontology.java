package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Ontology extends CommonMeta {
    @JsonProperty("ai_context")
    private AIContext aiContext;
    private List<OntologyObject> objects;
    private List<Relation> relations;
    private List<Metric> metrics;
    private List<Action> actions;
    private List<Runbook> runbooks;
}
