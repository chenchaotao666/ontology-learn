package com.example.ontologyaction.action.executor.script;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;

import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

// 仅适用于可信脚本，独立进程不能提供完整的主机隔离。
@Component
public class ProcessSandboxScriptExecutor implements ScriptExecutor {
    public boolean available() {
        return Files.isExecutable(Path.of("/bin/bash"));
    }

    public ScriptResult execute(ScriptRequest request) {
        boolean shell = request.getScriptType() == ScriptType.BASH;
        var command =
                List.of(
                        "/bin/bash",
                        "-c",
                        "ulimit -v \"$1\" && exec timeout \"$2\" \"$3\" \"$4\"",
                        "script",
                        Long.toString(request.getMemoryLimitMb() * 1024),
                        Long.toString(request.getTimeoutSec()),
                        shell ? "bash" : "python3",
                        shell ? "script.sh" : "script.py");
        var builder = new ProcessBuilder(command);
        builder.environment().clear();
        builder.environment().put("PATH", "/usr/bin:/bin");
        if (request.getParams() != null)
            request.getParams()
                    .forEach(
                            (k, v) ->
                                    builder.environment()
                                            .put(
                                                    "IN_" + normalizeEnvKey(k),
                                                    Objects.toString(v, "")));
        return run(builder, request, false);
    }

    static String normalizeEnvKey(String key) {
        return key.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_");
    }

    static ScriptResult run(ProcessBuilder builder, ScriptRequest request, boolean docker) {
        long start = System.currentTimeMillis();
        Path dir = null;
        Process process = null;
        var result = ScriptResult.builder().exitCode(-1);
        try {
            dir = Files.createTempDirectory("action-script-");
            String file = request.getScriptType() == ScriptType.BASH ? "script.sh" : "script.py";
            Path script = Files.writeString(dir.resolve(file), request.getScript(), UTF_8);
            if (docker) {
                if (dir.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                    Files.setPosixFilePermissions(
                            dir,
                            java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
                    Files.setPosixFilePermissions(
                            script,
                            java.nio.file.attribute.PosixFilePermissions.fromString("r--r--r--"));
                }
                builder.command().set(builder.command().indexOf("APP_MOUNT"), dir + ":/app:ro");
            }
            process = builder.directory(dir.toFile()).start();
            process.getOutputStream().close();
            var stdout = read(process.getInputStream());
            var stderr = read(process.getErrorStream());
            boolean done = process.waitFor(request.getTimeoutSec() + 1, TimeUnit.SECONDS);
            if (!done) result.timeout(true).message("脚本执行超时");
            else {
                int exit = process.exitValue();
                result.exitCode(exit)
                        .success(exit == 0)
                        .timeout(exit == 124)
                        .stdout(stdout.get(2, TimeUnit.SECONDS))
                        .stderr(stderr.get(2, TimeUnit.SECONDS))
                        .message(exit == 0 ? "success" : exit == 124 ? "脚本执行超时" : "脚本退出码 " + exit);
            }
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            result.success(false).message(e.getMessage());
        } finally {
            if (process != null && process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
            if (dir != null)
                try (var files = Files.walk(dir)) {
                    for (Path p : files.sorted(Comparator.reverseOrder()).toList())
                        Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
        }
        return result.durationMs(System.currentTimeMillis() - start).build();
    }

    private static CompletableFuture<String> read(InputStream stream) {
        return CompletableFuture.supplyAsync(
                () -> {
                    try (stream) {
                        byte[] data = stream.readNBytes(1 << 20);
                        stream.transferTo(OutputStream.nullOutputStream());
                        return new String(data, UTF_8);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
    }
}
