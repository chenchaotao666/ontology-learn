package com.example.ontologyaction.action.dto;

import com.example.ontologyaction.action.entity.*;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
public class ActionDefinitionDto {
    private Long id;

    @NotBlank
    @Size(max = 128)
    private String name;

    @Size(max = 128)
    private String displayName;

    private String description;
    private String version = "1.0.0";
    private String category;

    @NotBlank
    @Size(max = 128)
    private String targetObject;

    @NotBlank private String operation;
    private ActionStatus status = ActionStatus.DRAFT;
    private JsonNode inputSchema;
    private JsonNode outputSchema;
    private JsonNode sampleParams;
    private JsonNode precondition;
    @NotNull private JsonNode executor;
    private String sideEffects;
    private JsonNode approvalPolicy;
    private int timeoutMs = 30000;
    private JsonNode retryPolicy;
    private boolean idempotent = false;
    private JsonNode idempotencyConfig;
    private JsonNode tags;
    private JsonNode authRequirement;
    private boolean auditEnabled = true;
    private String createdBy;
}
