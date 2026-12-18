package com.example.ontologyaction.action.executor.script;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.TimeUnit;

@Component
public class DockerSandboxScriptExecutor implements ScriptExecutor {
    private static final Map<ScriptType, String> DEFAULT_IMAGE =
            Map.of(ScriptType.PYTHON3, "python:3.11-alpine", ScriptType.BASH, "alpine:3.19");

    public boolean available() {
        try {
            var p =
                    new ProcessBuilder("docker", "info")
                            .redirectErrorStream(true)
                            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                            .start();
            if (p.waitFor(10, TimeUnit.SECONDS)) return p.exitValue() == 0;
            p.destroyForcibly();
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
        }
        return false;
    }

    public ScriptResult execute(ScriptRequest request) {
        boolean shell = request.getScriptType() == ScriptType.BASH;
        String image = request.getImage();
        if (image == null || image.isBlank()) image = DEFAULT_IMAGE.get(request.getScriptType());
        if (image.startsWith("-")) throw new IllegalArgumentException("无效镜像");
        var cmd =
                new ArrayList<>(
                        List.of(
                                "docker",
                                "run",
                                "--rm",
                                "--network=none",
                                "--memory",
                                request.getMemoryLimitMb() + "m",
                                "--cpus",
                                Double.toString(request.getCpuLimit()),
                                "--user",
                                "65534:65534",
                                "--read-only",
                                "--tmpfs",
                                "/tmp:rw,size=16m",
                                "-v",
                                "APP_MOUNT",
                                "-w",
                                "/app"));
        if (request.getParams() != null)
            request.getParams()
                    .forEach(
                            (k, v) -> {
                                cmd.add("-e");
                                cmd.add(
                                        "IN_"
                                                + ProcessSandboxScriptExecutor.normalizeEnvKey(k)
                                                + "="
                                                + Objects.toString(v, ""));
                            });
        cmd.addAll(
                List.of(
                        image,
                        "timeout",
                        Long.toString(request.getTimeoutSec()),
                        shell ? "sh" : "python3",
                        shell ? "/app/script.sh" : "/app/script.py"));
        return ProcessSandboxScriptExecutor.run(new ProcessBuilder(cmd), request, true);
    }
}
