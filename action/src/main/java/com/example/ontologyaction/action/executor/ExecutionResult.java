package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
@Builder
public class ExecutionResult {
    private boolean success;
    private String type;
    private Integer exitCode;
    private Integer statusCode;
    private JsonNode output;
    private String rawOutput;
    private String stderr;
    private String message;
    private long durationMs;
    @Builder.Default private int attemptCount = 1;
}
