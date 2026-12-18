package com.example.ontologyaction.action.executor.script;

import com.example.ontologyaction.action.entity.*;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
@Builder
public class ScriptRequest {
    private ScriptType scriptType;
    private String script;
    private Map<String, Object> params;
    private String image;
    @Builder.Default private long timeoutSec = 30;
    @Builder.Default private long memoryLimitMb = 128;
    @Builder.Default private double cpuLimit = 0.5;
}
