package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
public class AuditService {
    public static final String EVENT_SUBMIT = "SUBMIT";
    public static final String EVENT_VALIDATE = "VALIDATE";
    public static final String EVENT_PERMISSION = "PERMISSION";
    public static final String EVENT_PRECONDITION = "PRECONDITION";
    public static final String EVENT_APPROVAL = "APPROVAL";
    public static final String EVENT_EXECUTE = "EXECUTE";
    public static final String EVENT_RETRY = "RETRY";
    public static final String EVENT_SUCCESS = "SUCCESS";
    public static final String EVENT_FAIL = "FAIL";
    public static final String EVENT_SKIP = "SKIP";
    private final AuditLogRepository repository;

    public void record(
            String executionId,
            String actionCode,
            String event,
            String operator,
            String ip,
            String message,
            Map<String, Object> detail) {
        var entry = new AuditLog();
        entry.setExecutionId(executionId);
        entry.setActionCode(actionCode);
        entry.setEvent(event);
        entry.setOperator(operator);
        entry.setOperatorIp(ip);
        entry.setMessage(message);
        entry.setDetail(detail == null ? null : JsonUtils.toJson(detail));
        try {
            repository.save(entry);
        } catch (Exception e) {
            log.error("审计写入失败", e);
        }
    }
}
