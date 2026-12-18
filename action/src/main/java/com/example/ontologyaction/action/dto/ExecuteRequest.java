package com.example.ontologyaction.action.dto;

import com.example.ontologyaction.action.entity.*;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
public class ExecuteRequest {
    @NotBlank private String actionCode;
    private String ontologyId;
    private Map<String, Object> params;
    private String idempotencyKey;
    private boolean async = false;
    private String triggerType = "API";
    private String scriptBody;
    private String scriptType;
    private String scriptName;
    private Integer timeoutMs;
    private String category;
    private String operation;
    private String url;
    private String method;
    private Map<String, String> headers;
    private JsonNode outputSchema;
    private String cliNeResId;
    private List<String> cliCommands;
    private String cliBaseUrl;
}
