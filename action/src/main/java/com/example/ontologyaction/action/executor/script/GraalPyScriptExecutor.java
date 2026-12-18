package com.example.ontologyaction.action.executor.script;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;

import org.graalvm.polyglot.*;
import org.graalvm.polyglot.io.IOAccess;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.*;

@Component
@lombok.RequiredArgsConstructor
public class GraalPyScriptExecutor implements ScriptExecutor {
    private final ProcessSandboxScriptExecutor processExecutor;

    public boolean available() {
        try (Engine engine = Engine.create()) {
            return engine.getLanguages().containsKey("python");
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public ScriptResult execute(ScriptRequest request) {
        if (request.getScriptType() != ScriptType.PYTHON3) return processExecutor.execute(request);
        long start = System.currentTimeMillis();
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        var result = ScriptResult.builder().exitCode(-1);
        var pool = Executors.newSingleThreadExecutor();
        try (Context context =
                Context.newBuilder("python")
                        .allowHostAccess(HostAccess.NONE)
                        .allowHostClassLookup(s -> false)
                        .allowIO(IOAccess.NONE)
                        .out(out)
                        .err(err)
                        .build()) {
            StringBuilder script = new StringBuilder("import os\n");
            if (request.getParams() != null)
                request.getParams()
                        .forEach(
                                (k, v) ->
                                        script.append("os.environ[")
                                                .append(
                                                        JsonUtils.toJson(
                                                                "IN_"
                                                                        + ProcessSandboxScriptExecutor
                                                                                .normalizeEnvKey(
                                                                                        k)))
                                                .append("]=")
                                                .append(JsonUtils.toJson(Objects.toString(v, "")))
                                                .append("\n"));
            script.append(request.getScript());
            Future<?> task = pool.submit(() -> context.eval("python", script.toString()));
            try {
                task.get(request.getTimeoutSec(), TimeUnit.SECONDS);
                result.exitCode(0).success(true).message("success");
            } catch (TimeoutException | InterruptedException e) {
                context.close(true);
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                result.timeout(true).message("脚本超时或中断");
            }
        } catch (Exception e) {
            result.success(false).message(e.getMessage());
        } finally {
            pool.shutdownNow();
        }
        return result.stdout(out.toString(UTF_8))
                .stderr(err.toString(UTF_8))
                .durationMs(System.currentTimeMillis() - start)
                .build();
    }
}
