package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EffectDef {
    private String targetObject;
    private String targetField;
    private String operation;
    private Object value;
    private String fromValue;
    private String toValue;
    private String condition;
    private String duration;
}
