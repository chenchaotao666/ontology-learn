package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AIContext {
    private String instructions;
    private List<String> synonyms;
    @JsonProperty("verified_queries")
    private List<VerifiedQuery> verifiedQueries;
    @JsonProperty("denied_patterns")
    private List<String> deniedPatterns;
    @JsonProperty("typical_dimensions")
    private List<String> typicalDimensions;
    @JsonProperty("schedule_cron")
    private String scheduleCron;
    @JsonProperty("automation_type")
    private String automationType;
}
