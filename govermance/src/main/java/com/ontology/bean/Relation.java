package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Relation extends CommonMeta {
    @JsonIgnore
    private String ontologyId;
    private String from;
    private String to;
    @JsonProperty("join_condition")
    private String joinCondition;
    @JsonProperty("from_columns")
    private List<String> fromColumns;
    @JsonProperty("to_columns")
    private List<String> toColumns;
    @JsonProperty("fields_mapping")
    private Map<String, String> fieldsMapping;
    @JsonProperty("link_type")
    private String linkType;
    private String multiplicity;
    @JsonProperty("join_type")
    private String joinType;
    @JsonProperty("direction_label")
    private Map<String, Object> directionLabel;
    @JsonProperty("is_active")
    private Boolean isActive;
    @JsonProperty("ai_context")
    private AIContext aiContext;
}
