package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

@Component
public class HttpActionExecutor implements ActionExecutor {
    private final HttpClient client =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

    @Override
    public ExecutionResult execute(ActionDefinition def, Map<String, Object> params) {
        JsonNode cfg = def.getExecutor();
        if (cfg == null || cfg.path("url").asText("").isBlank())
            throw new BizException(ResultCode.VALIDATION_ERROR, "HTTP 动作缺少 url");
        String url = substitute(cfg.path("url").asText(), params);
        String method = cfg.path("method").asText("POST").toUpperCase(Locale.ROOT);
        Set<Integer> codes = new HashSet<>();
        cfg.path("successCodes").forEach(c -> codes.add(c.asInt()));
        if (codes.isEmpty()) codes.addAll(Set.of(200, 201, 202, 204));
        long start = System.currentTimeMillis();
        var result = ExecutionResult.builder().type("HTTP");
        try {
            var request =
                    HttpRequest.newBuilder(URI.create(url))
                            .timeout(
                                    Duration.ofMillis(
                                            Math.max(
                                                    1000,
                                                    cfg.path("timeoutMs")
                                                            .asLong(def.getTimeoutMs()))));
            cfg.path("headers")
                    .fields()
                    .forEachRemaining(
                            e ->
                                    request.header(
                                            e.getKey(), substitute(e.getValue().asText(), params)));
            String template = cfg.path("bodyTemplate").asText("");
            String body =
                    template.isBlank() ? JsonUtils.toJson(params) : substitute(template, params);
            boolean sendBody = !Set.of("GET", "HEAD").contains(method);
            if (sendBody && !request.build().headers().firstValue("Content-Type").isPresent())
                request.header("Content-Type", "application/json");
            request.method(
                    method,
                    sendBody
                            ? HttpRequest.BodyPublishers.ofString(body)
                            : HttpRequest.BodyPublishers.noBody());
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            result.success(codes.contains(response.statusCode()))
                    .statusCode(response.statusCode())
                    .message("HTTP " + response.statusCode())
                    .rawOutput(response.body())
                    .output(
                            JsonUtils.buildStructuredOutput(
                                    def.getOutputSchema(), response.body()));
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            result.success(false).message("HTTP 调用异常 " + e.getMessage());
        }
        return result.durationMs(System.currentTimeMillis() - start).build();
    }

    private String substitute(String value, Map<String, Object> params) {
        if (params != null)
            for (var e : params.entrySet())
                value = value.replace("{{" + e.getKey() + "}}", Objects.toString(e.getValue(), ""));
        return value;
    }
}
