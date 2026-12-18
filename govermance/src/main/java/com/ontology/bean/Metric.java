package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Metric extends CommonMeta {
    @JsonIgnore
    private String ontologyId;
    private String type;
    @JsonProperty("type_params")
    private Map<String, Object> typeParams;
    private String expression;
    private String filter;
    @JsonProperty("time_grain")
    private String timeGrain;
    @JsonProperty("cumulative_window")
    private String cumulativeWindow;
    @JsonProperty("grain_to_date")
    private Boolean grainToDate;
    private List<String> dimensions;
    @JsonProperty("ai_context")
    private AIContext aiContext;
}
