package com.example.ontologyaction.action.entity;

import jakarta.persistence.*;

import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

@Data
@Entity
@Table(
        name = "t_audit_log",
        indexes = {
            @Index(name = "idx_audit_execution", columnList = "executionId"),
            @Index(name = "idx_audit_action", columnList = "actionCode"),
            @Index(name = "idx_audit_time", columnList = "createdAt")
        })
public class AuditLog implements java.io.Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 64)
    private String executionId;

    @Column(length = 128)
    private String actionCode;

    @Column(nullable = false, length = 32)
    private String event;

    @Column(length = 64)
    private String operator;

    @Column(length = 64)
    private String operatorIp;

    @Column(length = 1024)
    private String message;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
