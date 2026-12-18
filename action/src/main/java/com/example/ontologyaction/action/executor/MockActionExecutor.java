package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class MockActionExecutor implements ActionExecutor {
    @Value("${mock.enabled:true}")
    private boolean enabled;

    private final Map<String, List<JsonNode>> caseObservations = new LinkedHashMap<>();
    private final Map<String, JsonNode> legacyMockMap = new LinkedHashMap<>();

    @PostConstruct
    public void loadMockData() {
        if (!enabled) return;
        for (String name : List.of("Mock_API.json", "mock-observations.json")) {
            var file = new ClassPathResource(name);
            if (!file.exists()) continue;
            try (var in = file.getInputStream()) {
                var root = JsonUtils.mapper().readTree(in);
                for (var item : root.path("cases")) {
                    var observations = new ArrayList<JsonNode>();
                    item.path("observations").forEach(observations::add);
                    caseObservations.put(item.path("case_id").asText(), observations);
                }
                root.path("mockMap")
                        .fields()
                        .forEachRemaining(
                                e ->
                                        legacyMockMap.put(
                                                e.getKey(),
                                                e.getValue().has("output")
                                                        ? e.getValue().get("output")
                                                        : e.getValue()));
            } catch (Exception e) {
                throw new IllegalStateException(name, e);
            }
        }
    }

    public Set<String> availableCases() {
        return new LinkedHashSet<>(caseObservations.keySet());
    }

    public Set<String> availableActions() {
        Set<String> actions = new TreeSet<>();
        caseObservations
                .values()
                .forEach(list -> list.forEach(o -> actions.add(o.path("action").asText())));
        legacyMockMap.keySet().forEach(k -> actions.add(k.split("[|]", 2)[0]));
        return actions;
    }

    public Set<String> targetRefsOf(String caseId, String action) {
        return caseObservations.getOrDefault(caseId, List.of()).stream()
                .filter(o -> action.equals(o.path("action").asText()) && o.hasNonNull("target_ref"))
                .map(o -> o.get("target_ref").asText())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private JsonNode matchObservation(List<JsonNode> observations, String action, String target) {
        JsonNode similar = null;
        for (int i = observations.size() - 1; i >= 0; i--) {
            var o = observations.get(i);
            if (!action.equals(o.path("action").asText())) continue;
            String ref = o.path("target_ref").asText("");
            if (target == null || target.isBlank() || target.equals(ref)) return o;
            if (similar == null && target.split(":", 2)[0].equals(ref.split(":", 2)[0]))
                similar = o;
        }
        return similar;
    }

    public Map<String, Object> lookup(String caseId, String action, String targetRef) {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("caseId", caseId);
        resp.put("action", action);
        resp.put("targetRef", targetRef);
        resp.put("status", "FAILED");
        if (action == null || action.isBlank()) {
            resp.put("message", "action 不能为空");
            return resp;
        }
        if (caseId != null && !caseId.isBlank()) {
            var hit =
                    matchObservation(
                            caseObservations.getOrDefault(caseId, List.of()), action, targetRef);
            if (hit != null) {
                hit.fields().forEachRemaining(e -> resp.put(e.getKey(), e.getValue()));
                resp.put("status", hit.path("status").asText("SUCCESS"));
                hit.path("result")
                        .fields()
                        .forEachRemaining(e -> resp.put(e.getKey(), e.getValue()));
                return resp;
            }
        } else {
            var hit = legacyMockMap.get(action + "|" + targetRef);
            if (hit != null) {
                resp.put("status", "SUCCESS");
                resp.put("output", hit);
                return resp;
            }
        }
        resp.put("message", "未匹配到 Mock 数据");
        return resp;
    }

    private String first(Map<String, Object> params, String... keys) {
        for (String k : keys)
            if (!Objects.toString(params.get(k), "").isBlank()) return params.get(k).toString();
        return null;
    }

    @Override
    public ExecutionResult execute(ActionDefinition def, Map<String, Object> params) {
        long start = System.currentTimeMillis();
        var hit =
                lookup(
                        first(params, "case_id", "caseId", "caseID"),
                        def.getName(),
                        first(params, "target_ref", "targetRef", "target", "ne_id"));
        return ExecutionResult.builder()
                .type("MOCK")
                .success(!"FAILED".equalsIgnoreCase(hit.get("status").toString()))
                .message(Objects.toString(hit.get("message"), "Mock 命中"))
                .output((JsonNode) hit.get("output"))
                .rawOutput(JsonUtils.toJson(hit.get("output")))
                .durationMs(System.currentTimeMillis() - start)
                .build();
    }
}
