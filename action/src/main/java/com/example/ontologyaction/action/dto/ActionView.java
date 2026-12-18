package com.example.ontologyaction.action.dto;

import com.example.ontologyaction.action.entity.*;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionView {
    private String id;
    private String name;
    private String displayName;
    private String description;
    private String version;
    private String ontologyId;
    private String category;
    private String targetObject;
    private String operation;
    private String status;
    private JsonNode executor;
    private JsonNode inputSchema;
    private JsonNode sampleParams;
    private JsonNode approvalPolicy;
    private String sideEffects;
    private Integer timeoutMs;
    private Boolean idempotent;
    private Boolean auditEnabled;
    private JsonNode tags;
    private String createdAt;
    private String updatedAt;
}
