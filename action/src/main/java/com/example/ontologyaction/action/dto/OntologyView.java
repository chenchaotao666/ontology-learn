package com.example.ontologyaction.action.dto;

import com.example.ontologyaction.action.entity.*;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.util.*;

@Data
@Builder
public class OntologyView {
    private String id;
    private String name;
    private String displayName;
    private String description;
    private String version;
    private String launchStage;
    private String owner;
    private JsonNode tags;
    private String status;
    private String operation;
    private String category;
    private JsonNode executor;
    private int actionCount;
    private String createdAt;
    private String updatedAt;
}
