package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Field {
    private String name;
    private String displayName;
    @JsonProperty("displayName_CN")
    private String displayNameCn;
    private String description;
    @JsonProperty("description_CN")
    private String descriptionCn;
    private Map<String, String> tags;
    private Map<String, Object> properties;
    @JsonProperty("ai_context")
    private AIContext aiContext;
    @JsonProperty("data_type")
    private String dataType;
    @JsonProperty("semantic_type")
    private String semanticType;
    private String expression;
    @JsonProperty("is_nullable")
    private Boolean isNullable;
    @JsonProperty("default_value")
    private String defaultValue;
    private List<String> constraints;
    @JsonProperty("enum_values")
    private List<String> enumValues;
    @JsonProperty("range_constraint")
    private Map<String, Object> rangeConstraint;
}
