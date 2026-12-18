package com.example.ontologyaction.action.entity;

import jakarta.persistence.*;

import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

@Data
@Entity
@Table(
        name = "t_execution",
        indexes = {
            @Index(name = "uk_execution_id", columnList = "executionId", unique = true),
            @Index(name = "uk_execution_idemkey", columnList = "idempotencyKey", unique = true),
            @Index(name = "idx_execution_action", columnList = "actionCode"),
            @Index(name = "idx_execution_status", columnList = "status")
        })
public class ExecutionRecord implements java.io.Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String executionId;

    @Column(nullable = false, length = 128)
    private String actionCode;

    @Column(length = 128)
    private String actionName;

    @Column(length = 255)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ExecutionStatus status;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String requestPayload;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String result;

    @Column(nullable = false)
    private int attemptCount = 0;

    @Column(nullable = false)
    private int maxAttempts = 1;

    @Column(length = 16)
    private String triggerType;

    @Column(length = 64)
    private String operator;

    @Column(length = 64)
    private String operatorIp;

    @Column(length = 16)
    private String approvalStatus;

    @Column(length = 64)
    private String approvalBy;

    private LocalDateTime approvalTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String errorMsg;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (startTime == null) startTime = LocalDateTime.now();
    }
}
