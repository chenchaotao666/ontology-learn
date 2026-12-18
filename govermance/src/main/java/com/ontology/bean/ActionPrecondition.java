package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ActionPrecondition {
    private String name;
    private String description;
    private Map<String, Object> expression;
    private String failureMessage;
    private String severity;
}
