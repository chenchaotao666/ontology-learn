package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class NetmasterCliExecutor implements ActionExecutor {
    public static final String CLI_PATH = "/rest/netmasterservice/v1/api/cli-config/query";

    @Value("${action.cli.base-url:http://127.0.0.1:18090}")
    private String defaultBaseUrl;

    @Value("${action.cli.timeout-ms:30000}")
    private long defaultTimeoutMs;

    @Override
    public ExecutionResult execute(ActionDefinition def, Map<String, Object> params) {
        JsonNode cfg = def.getExecutor();
        if (cfg == null) throw new BizException(ResultCode.VALIDATION_ERROR, "CLI 配置缺失");
        String base = cfg.path("baseUrl").asText("");
        if (base.isBlank()) base = defaultBaseUrl;
        String neResId = Objects.toString(params.get("neResId"), cfg.path("neResId").asText(""));
        var commands = new ArrayList<String>();
        for (var src : List.of(JsonUtils.toNode(params), cfg)) {
            src.path("commands").forEach(c -> commands.add(c.asText()));
            if (commands.isEmpty() && src.hasNonNull("command"))
                commands.add(src.get("command").asText());
            if (!commands.isEmpty()) break;
        }
        if (commands.isEmpty()) throw new BizException(ResultCode.VALIDATION_ERROR, "CLI 命令不能为空");
        var http = new ActionDefinition();
        http.setExecutor(
                JsonUtils.toNode(
                        Map.of(
                                "url",
                                base.replaceAll("/+$", "") + CLI_PATH,
                                "method",
                                "POST",
                                "timeoutMs",
                                cfg.path("timeoutMs").asLong(defaultTimeoutMs))));
        var result =
                new HttpActionExecutor()
                        .execute(http, Map.of("neResId", neResId, "commands", commands));
        result.setType("NETMASTER_CLI");
        if (result.isSuccess()) {
            try {
                var response = JsonUtils.mapper().readTree(result.getRawOutput());
                result.setSuccess(
                        result.getStatusCode() == 200
                                && response.path("isSuccess").asBoolean(false));
                result.setOutput(response.get("queryResult"));
                result.setMessage(
                        result.isSuccess()
                                ? "success"
                                : response.path("errorMsg").asText("CLI 执行失败"));
            } catch (Exception e) {
                result.setSuccess(false);
                result.setMessage(e.getMessage());
            }
        }
        return result;
    }
}
