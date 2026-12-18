package com.example.ontologyaction.action.dto;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.validation.constraints.*;

import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

@Data
public class ExecutionDetailVO {
    private String executionId;
    private String actionCode;
    private String actionName;
    private String status;
    private JsonNode requestPayload;
    private JsonNode result;
    private int attemptCount = 0;
    private int maxAttempts = 1;
    private String triggerType;
    private String operator;
    private String operatorIp;
    private String approvalStatus;
    private String approvalBy;
    private LocalDateTime approvalTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long durationMs;
    private String errorMsg;
    private LocalDateTime createdAt;

    public static ExecutionDetailVO from(ExecutionRecord record) {
        ExecutionDetailVO vo = new ExecutionDetailVO();
        org.springframework.beans.BeanUtils.copyProperties(record, vo);
        vo.setStatus(record.getStatus() == null ? null : record.getStatus().name());
        vo.setRequestPayload(toNode(record.getRequestPayload()));
        vo.setResult(JsonUtils.trimExecutionResult(toNode(record.getResult())));
        return vo;
    }

    private static JsonNode toNode(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return JsonUtils.mapper().readTree(json);
        } catch (Exception e) {
            return null;
        }
    }
}
