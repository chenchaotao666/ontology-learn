package com.example.ontologyaction.action.executor.script;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@lombok.RequiredArgsConstructor
public class ScriptSandboxManager {
    private final GraalPyScriptExecutor graalPyExecutor;
    private final DockerSandboxScriptExecutor dockerExecutor;
    private final ProcessSandboxScriptExecutor processExecutor;

    @Value("${action.script.executor:auto}")
    private String executorMode;

    public ScriptExecutor resolve() {
        return switch (Objects.toString(executorMode, "auto").trim().toLowerCase(Locale.ROOT)) {
            case "graalpy" -> graalPyExecutor;
            case "docker" -> dockerExecutor;
            case "process" -> processExecutor;
            default ->
                    graalPyExecutor.available()
                            ? graalPyExecutor
                            : dockerExecutor.available() ? dockerExecutor : processExecutor;
        };
    }

    public boolean isGraalPyMode() {
        return resolve() instanceof GraalPyScriptExecutor;
    }

    public boolean isDockerMode() {
        return resolve() instanceof DockerSandboxScriptExecutor;
    }
}
