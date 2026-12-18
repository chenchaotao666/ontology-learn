package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.executor.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ExecutionOrchestrator {
    private final ActionDefinitionService definitionService;
    private final ValidationService validationService;
    private final PermissionService permissionService;
    private final PreconditionService preconditionService;
    private final IdempotencyService idempotencyService;
    private final RetryService retryService;
    private final ApprovalService approvalService;
    private final AuditService auditService;
    private final ExecutorFactory executorFactory;
    private final ExecutionRecordRepository executionRepository;
    private final ThreadPoolTaskExecutor actionTaskExecutor;

    public ExecuteResponse execute(ExecuteRequest req, String operator, String ip) {
        ActionDefinition def;
        try {
            def = loadDefinition(req);
        } catch (BizException e) {
            var failed =
                    prepare(
                            new ExecutionRecord(),
                            req,
                            Objects.toString(req.getActionCode(), "UNKNOWN"),
                            operator,
                            ip);
            return fail(failed, e.getMessage());
        }
        String key = idempotencyService.resolveKey(def, req.getParams(), req.getIdempotencyKey());
        long window =
                def.getIdempotencyConfig() == null
                        ? 300
                        : def.getIdempotencyConfig().path("dedupWindowSec").asLong(300);
        var decision = idempotencyService.decide(key, window > 0 ? window : 300);
        if (decision.replay != null) {
            audit(decision.replay, "SKIP", "幂等命中");
            return response(decision.replay, "幂等回放", true);
        }
        var r =
                prepare(
                        decision.reuse == null ? new ExecutionRecord() : decision.reuse,
                        req,
                        def.getName(),
                        operator,
                        ip);
        r.setIdempotencyKey(key);
        r.setMaxAttempts(
                def.getRetryPolicy() == null
                        ? 1
                        : Math.max(1, def.getRetryPolicy().path("maxAttempts").asInt(1)));
        try {
            executionRepository.save(r);
        } catch (DataIntegrityViolationException e) {
            throw new BizException(ResultCode.IDEMPOTENCY_CONFLICT);
        }
        audit(r, "SUBMIT", "提交执行");
        if (!req.isAsync()) return orchestrate(def, r, req);
        try {
            actionTaskExecutor.execute(() -> orchestrate(def, r, req));
        } catch (RuntimeException e) {
            return fail(r, e.getMessage());
        }
        return ExecuteResponse.builder()
                .executionId(r.getExecutionId())
                .actionCode(def.getName())
                .status(ExecutionStatus.RUNNING)
                .message("已提交异步执行")
                .idempotencyKey(key)
                .build();
    }

    private ExecutionRecord prepare(
            ExecutionRecord r, ExecuteRequest req, String name, String operator, String ip) {
        if (r.getExecutionId() == null)
            r.setExecutionId(UUID.randomUUID().toString().replace("-", ""));
        r.setActionCode(name);
        r.setActionName(name);
        r.setStatus(ExecutionStatus.PENDING);
        r.setAttemptCount(0);
        r.setResult(null);
        r.setErrorMsg(null);
        r.setEndTime(null);
        r.setDurationMs(null);
        r.setApprovalStatus(null);
        r.setApprovalBy(null);
        r.setApprovalTime(null);
        r.setTriggerType(req.isAsync() ? "API_ASYNC" : req.getTriggerType());
        r.setOperator(operator);
        r.setOperatorIp(ip);
        r.setRequestPayload(JsonUtils.toJson(req.getParams() == null ? Map.of() : req.getParams()));
        r.setStartTime(LocalDateTime.now());
        return r;
    }

    private ActionDefinition loadDefinition(ExecuteRequest req) {
        if (present(req.getScriptBody())) return buildTempScript(req);
        if (present(req.getUrl())) return buildTempHttp(req);
        if (present(req.getCliNeResId())) return buildTempCli(req);
        if (!present(req.getActionCode()))
            throw new BizException(ResultCode.BAD_REQUEST, "动作编码不能为空");
        return definitionService.loadExecutable(req.getOntologyId(), req.getActionCode());
    }

    private boolean present(String s) {
        return s != null && !s.isBlank();
    }

    private ActionDefinition temporary(
            ExecuteRequest req, String name, Map<String, Object> executor) {
        boolean script = "temp_script".equals(name);
        String category =
                present(req.getCategory())
                        ? req.getCategory().trim()
                        : script ? "FUNCTION" : "INTEGRATION";
        String operation =
                present(req.getOperation())
                        ? req.getOperation().trim()
                        : script ? "FUNCTION" : "EXTERNAL_CALL";
        ActionCategoryOperationValidator.validate(category, operation);
        var def = new ActionDefinition();
        def.setName(present(req.getScriptName()) ? req.getScriptName().trim() : name);
        def.setDisplayName(def.getName());
        def.setCategory(category);
        def.setOperation(operation);
        def.setTargetObject("temp_cli".equals(name) ? "NeDevice" : "temporary");
        def.setStatus(ActionStatus.ENABLED);
        def.setTimeoutMs(
                req.getTimeoutMs() != null && req.getTimeoutMs() > 0 ? req.getTimeoutMs() : 30000);
        def.setExecutor(JsonUtils.toNode(executor));
        JsonNode schema = req.getOutputSchema();
        if (schema != null && schema.isTextual()) {
            try {
                schema = JsonUtils.mapper().readTree(schema.asText());
            } catch (Exception ignored) {
                schema = null;
            }
        }
        if (schema != null && schema.isContainerNode()) def.setOutputSchema(schema);
        return def;
    }

    private ActionDefinition buildTempScript(ExecuteRequest req) {
        return temporary(
                req,
                "temp_script",
                Map.of(
                        "type",
                        "SCRIPT",
                        "scriptBody",
                        req.getScriptBody(),
                        "scriptType",
                        present(req.getScriptType()) ? req.getScriptType() : "PYTHON3"));
    }

    private ActionDefinition buildTempHttp(ExecuteRequest req) {
        String method =
                present(req.getMethod()) ? req.getMethod().trim().toUpperCase(Locale.ROOT) : "POST";
        if (!Set.of("GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS").contains(method))
            throw new BizException(ResultCode.VALIDATION_ERROR, "HTTP 方法不合法 " + method);
        return temporary(
                req,
                "temp_http",
                Map.of(
                        "type",
                        "REMOTE_HTTP",
                        "method",
                        method,
                        "url",
                        req.getUrl().trim(),
                        "headers",
                        req.getHeaders() == null ? Map.of() : req.getHeaders()));
    }

    private ActionDefinition buildTempCli(ExecuteRequest req) {
        Map<String, Object> cfg = new LinkedHashMap<>();
        cfg.put("type", "NETMASTER_CLI");
        cfg.put("neResId", req.getCliNeResId());
        if (req.getCliCommands() != null) cfg.put("commands", req.getCliCommands());
        if (present(req.getCliBaseUrl())) cfg.put("baseUrl", req.getCliBaseUrl());
        return temporary(req, "temp_cli", cfg);
    }

    private ExecuteResponse orchestrate(
            ActionDefinition def, ExecutionRecord r, ExecuteRequest req) {
        try {
            var validated = validationService.validate(def, req.getParams());
            audit(r, "VALIDATE", "参数校验通过");
            permissionService.check(def);
            audit(r, "PERMISSION", "权限校验通过");
            preconditionService.check(def, validated);
            audit(r, "PRECONDITION", "前置条件通过");
            if (approvalService.isApprovalRequired(def)) {
                r.setStatus(ExecutionStatus.APPROVAL_WAIT);
                r.setApprovalStatus("PENDING");
                executionRepository.save(r);
                audit(r, "APPROVAL", "进入待审批");
                return response(r, "需要审批确认，执行已挂起", false);
            }
            r.setStatus(ExecutionStatus.RUNNING);
            r.setStartTime(LocalDateTime.now());
            executionRepository.save(r);
            audit(r, "EXECUTE", "开始执行");
            ExecutionResult result =
                    retryService.executeWithRetry(
                            def, () -> executorFactory.get(def).execute(def, validated));
            r.setResult(JsonUtils.toJson(result));
            r.setDurationMs(result.getDurationMs());
            r.setAttemptCount(result.getAttemptCount());
            if (!result.isSuccess()) return fail(r, result.getMessage());
            r.setEndTime(LocalDateTime.now());
            r.setStatus(ExecutionStatus.SUCCESS);
            executionRepository.save(r);
            audit(r, "SUCCESS", "执行成功");
            return response(r, "执行成功", false);
        } catch (Exception e) {
            return fail(r, e.getMessage());
        }
    }

    private void audit(ExecutionRecord r, String event, String message) {
        auditService.record(
                r.getExecutionId(),
                r.getActionCode(),
                event,
                r.getOperator(),
                r.getOperatorIp(),
                message,
                null);
    }

    private ExecuteResponse fail(ExecutionRecord r, String message) {
        r.setStatus(ExecutionStatus.FAILED);
        r.setErrorMsg(message);
        r.setEndTime(LocalDateTime.now());
        executionRepository.save(r);
        audit(r, "FAIL", message);
        return response(r, message, false);
    }

    private ExecuteResponse response(ExecutionRecord r, String message, boolean replay) {
        return ExecuteResponse.builder()
                .executionId(r.getExecutionId())
                .actionCode(r.getActionCode())
                .status(r.getStatus())
                .result(ExecutionDetailVO.from(r).getResult())
                .message(message)
                .attempts(r.getAttemptCount())
                .durationMs(r.getDurationMs() == null ? 0 : r.getDurationMs())
                .idempotencyKey(r.getIdempotencyKey())
                .replay(replay)
                .approvalRequired(r.getStatus() == ExecutionStatus.APPROVAL_WAIT)
                .build();
    }
}
