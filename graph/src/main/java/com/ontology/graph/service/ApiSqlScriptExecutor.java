package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ontology.graph.config.RouterProperties;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.nio.file.*;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ApiSqlScriptExecutor {
    private final RouterProperties props;
    private final ObjectMapper mapper;

    public Map<String, Object> execute(String id, Map<String, Object> scriptParams) {
        if (!props.isPythonScriptEnabled() || props.getPythonScriptPath().isBlank())
            throw new IllegalArgumentException("未配置 Python 脚本");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("api-sql-");
            var out = dir.resolve("result.json");
            var trace = dir.resolve("trace.json");
            var pb =
                    new ProcessBuilder(
                            props.getPythonCommand(),
                            props.getPythonScriptPath(),
                            "--id",
                            id,
                            "--output",
                            out.toString(),
                            "--trace",
                            trace.toString());
            if (scriptParams != null && !scriptParams.isEmpty()) {
                Path config = dir.resolve("config.json");
                mapper.writeValue(config.toFile(), scriptParams);
                pb.command().addAll(List.of("--config", config.toString()));
            }
            PythonScriptExecutor.run(
                    pb,
                    Files.createFile(dir.resolve("stdin")),
                    dir.resolve("stdout"),
                    dir.resolve("stderr"),
                    props.getPythonScriptTimeoutMs());
            Map<String, Object> result = mapper.readValue(out.toFile(), new TypeReference<>() {});
            if (result == null || result.isEmpty()) throw new IllegalArgumentException("脚本输出为空");
            if (Files.isReadable(trace)) result.put("trace", mapper.readTree(trace.toFile()));
            return result;
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalArgumentException("脚本执行失败 " + id, e);
        } finally {
            PythonScriptExecutor.cleanup(dir);
        }
    }
}
