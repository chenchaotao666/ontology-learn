package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ParameterDef {
    private String name;
    private String type;
    private String dataType;
    private Boolean required;
    private String description;
    private List<String> enumValues;
    private String defaultValue;
}
