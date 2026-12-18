package com.example.ontologyaction.action.entity;

import com.example.ontologyaction.common.util.JsonNodeConverter;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.*;

import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

@Data
@Entity
@Table(
        name = "t_action",
        indexes = {
            @Index(name = "uk_action_name", columnList = "name", unique = true),
            @Index(name = "idx_action_status", columnList = "status")
        })
public class ActionDefinition implements java.io.Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 128)
    private String displayName;

    @Column(length = 1024)
    private String description;

    @Column(length = 32)
    private String version = "1.0.0";

    @Column(length = 32)
    private String category;

    @Column(nullable = false, length = 128)
    private String targetObject;

    @Column(nullable = false, length = 32)
    private String operation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ActionStatus status = ActionStatus.DRAFT;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode inputSchema;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode outputSchema;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode sampleParams;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode precondition;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode executor;

    @Column(length = 2048)
    private String sideEffects;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode approvalPolicy;

    @Column(nullable = false)
    private int timeoutMs = 30000;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode retryPolicy;

    @Column(nullable = false)
    private boolean idempotent = false;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode idempotencyConfig;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode tags;

    @Convert(converter = JsonNodeConverter.class)
    @Column(columnDefinition = "TEXT")
    private JsonNode authRequirement;

    @Column(nullable = false)
    private boolean auditEnabled = true;

    @Column(length = 64)
    private String createdBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (version == null || version.isBlank()) version = "1.0.0";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean approvalRequired() {
        return approvalPolicy != null && approvalPolicy.path("required").asBoolean(false);
    }

    public ExecutorType executorType() {
        if (executor == null || executor.path("type").asText("").isBlank()) return null;
        return ExecutorType.of(executor.path("type").asText());
    }
}
