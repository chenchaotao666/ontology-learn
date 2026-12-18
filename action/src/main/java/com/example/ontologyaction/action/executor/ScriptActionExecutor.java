package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.executor.script.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Component;

import java.util.*;

@Component
@lombok.RequiredArgsConstructor
public class ScriptActionExecutor implements ActionExecutor {
    private final ScriptSandboxManager sandboxManager;

    @Override
    public ExecutionResult execute(ActionDefinition def, Map<String, Object> params) {
        JsonNode cfg = def.getExecutor();
        if (cfg == null) throw new BizException(ResultCode.VALIDATION_ERROR, "缺少 executor 配置");
        String script = cfg.path("ScriptBody").asText("");
        if (script.isBlank()) script = cfg.path("scriptBody").asText("");
        if (script.isBlank()) throw new BizException(ResultCode.VALIDATION_ERROR, "脚本内容为空");
        String type = cfg.path("ScriptType").asText("");
        if (type.isBlank()) type = cfg.path("scriptType").asText("PYTHON3");
        ScriptType st;
        try {
            st =
                    ScriptType.valueOf(
                            switch (type.trim().toUpperCase(Locale.ROOT)) {
                                case "SHELL", "SH" -> "BASH";
                                case "PYTHON" -> "PYTHON3";
                                default -> type.trim().toUpperCase(Locale.ROOT);
                            });
        } catch (Exception e) {
            throw new BizException(ResultCode.VALIDATION_ERROR, "未知脚本类型 " + type);
        }
        ScriptRequest request =
                ScriptRequest.builder()
                        .scriptType(st)
                        .script(script)
                        .params(params)
                        .image(cfg.path("image").asText(null))
                        .timeoutSec(Math.max(1, def.getTimeoutMs() / 1000))
                        .memoryLimitMb(cfg.path("memoryLimitMb").asLong(128))
                        .cpuLimit(cfg.path("cpuLimit").asDouble(0.5))
                        .build();
        var sr = sandboxManager.resolve().execute(request);
        return ExecutionResult.builder()
                .type("SCRIPT")
                .success(sr.isSuccess())
                .exitCode(sr.getExitCode())
                .output(JsonUtils.buildStructuredOutput(def.getOutputSchema(), sr.getStdout()))
                .rawOutput(sr.getStdout())
                .stderr(sr.getStderr())
                .message(sr.getMessage())
                .durationMs(sr.getDurationMs())
                .build();
    }
}
