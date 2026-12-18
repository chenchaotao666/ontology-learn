package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ExecutorConfig {
    private String type;
    @JsonProperty("ScriptType")
    private String scriptType;
    @JsonProperty("ScriptBody")
    private String scriptBody;
    private String method;
    private String url;
    private Map<String, String> headers;
    private String queueName;
    private Boolean async;
    private Integer memoryLimitMb;
    private Double cpuLimit;
}
