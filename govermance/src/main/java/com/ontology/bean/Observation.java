package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Observation {
    private String name;
    private String description;
    @JsonProperty("phenomenon_type")
    private String phenomenonType;
    private String phenomenon;
    private List<Map<String, Object>> inputs;
    private List<Map<String, Object>> outputs;
    private List<Conclusion> conclusions;
    private Map<String, String> tags;
    private Map<String, Object> properties;
}
