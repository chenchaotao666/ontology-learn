package com.example.ontologyaction.action.dto;

import com.example.ontologyaction.action.entity.*;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
@Builder
public class ExecuteResponse {
    private String executionId;
    private String actionCode;
    private ExecutionStatus status;
    private JsonNode result;
    private String message;
    private int attempts;
    private long durationMs;
    private String idempotencyKey;
    private boolean replay;
    private boolean approvalRequired;
}
