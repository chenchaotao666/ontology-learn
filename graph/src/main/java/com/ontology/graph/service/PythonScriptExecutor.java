package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ontology.graph.config.RouterProperties;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class PythonScriptExecutor {
    private final RouterProperties props;
    private final ObjectMapper mapper;

    public boolean isEnabled() {
        return props.isPythonScriptEnabled() && !props.getPythonScriptPath().isBlank();
    }

    static void run(ProcessBuilder pb, Path input, Path stdout, Path stderr, long timeout)
            throws IOException, InterruptedException {
        Process p =
                pb.redirectInput(input.toFile())
                        .redirectOutput(stdout.toFile())
                        .redirectError(stderr.toFile())
                        .start();
        try {
            if (!p.waitFor(timeout > 0 ? timeout : 30000, TimeUnit.MILLISECONDS))
                throw new IOException("Python 执行超时");
            if (p.exitValue() != 0) throw new IOException(Files.readString(stderr));
        } finally {
            if (p.isAlive()) p.destroyForcibly();
        }
    }

    static void cleanup(Path dir) {
        if (dir == null) return;
        try (var files = Files.list(dir)) {
            for (var f : files.toList()) Files.deleteIfExists(f);
            Files.deleteIfExists(dir);
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(PythonScriptExecutor.class).warn("临时目录清理失败", e);
        }
    }

    public Map<String, Object> executeScript(
            String instanceKey, Map<String, Object> scriptParams, String objectName) {
        if (!isEnabled()) return Map.of("success", false, "error", "Python 脚本未启用");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("ontology-python-");
            var in = dir.resolve("input.json");
            var out = dir.resolve("output.json");
            var input = new LinkedHashMap<String, Object>();
            if (scriptParams != null) input.putAll(scriptParams);
            input.put("instanceKey", instanceKey);
            input.put("objectName", objectName);
            mapper.writeValue(in.toFile(), input);
            run(
                    new ProcessBuilder(props.getPythonCommand(), props.getPythonScriptPath()),
                    in,
                    out,
                    dir.resolve("stderr"),
                    props.getPythonScriptTimeoutMs());
            return mapper.readValue(out.toFile(), new TypeReference<>() {});
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return Map.of("success", false, "error", e.toString());
        } finally {
            cleanup(dir);
        }
    }
}
