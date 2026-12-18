package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
@lombok.extern.slf4j.Slf4j
public class PreconditionService {
    public void check(ActionDefinition def, Map<String, Object> params) {
        var conditions = def.getPrecondition();
        if (conditions == null || !conditions.isArray()) return;
        List<String> blocked = new ArrayList<>();
        for (JsonNode c : conditions) {
            if (evaluate(c, params)) continue;
            String reason = c.path("failureMessage").asText(c.path("name").asText("前置条件不满足"));
            if ("WARNING".equalsIgnoreCase(c.path("severity").asText())) log.warn("{}", reason);
            else blocked.add(reason);
        }
        if (!blocked.isEmpty())
            throw new BizException(ResultCode.PRECONDITION_FAILED, String.join("；", blocked));
    }

    private boolean evaluate(JsonNode c, Map<String, Object> params) {
        JsonNode expr = c.hasNonNull("expression") ? c.get("expression") : c;
        String op = expr.path("operator").asText("EXISTS").toUpperCase(Locale.ROOT);
        JsonNode actual = resolvePath(params, expr.path("field").asText(""));
        JsonNode expected = expr.path("value");
        boolean exists = actual != null && !actual.isNull();
        String value = exists ? actual.asText() : "";
        return switch (op) {
            case "EXISTS" -> exists;
            case "NOT_EXISTS" -> !exists;
            case "EMPTY" -> !exists || value.isEmpty();
            case "NOT_EMPTY" -> exists && !value.isEmpty();
            case "EQ" -> exists && value.equals(expected.asText());
            case "NE", "NEQ" -> !exists || !value.equals(expected.asText());
            case "GT" -> exists && compare(actual, expected) > 0;
            case "GE", "GTE" -> exists && compare(actual, expected) >= 0;
            case "LT" -> exists && compare(actual, expected) < 0;
            case "LE", "LTE" -> exists && compare(actual, expected) <= 0;
            case "IN" -> exists && inList(value, expected);
            case "NOT_IN" -> !exists || !inList(value, expected);
            case "CONTAINS" -> exists && value.contains(expected.asText());
            default -> throw new BizException(ResultCode.VALIDATION_ERROR, "未知前置条件操作符 " + op);
        };
    }

    private int compare(JsonNode a, JsonNode b) {
        try {
            return new java.math.BigDecimal(a.asText())
                    .compareTo(new java.math.BigDecimal(b.asText()));
        } catch (NumberFormatException e) {
            return a.asText().compareTo(b.asText());
        }
    }

    private boolean inList(String value, JsonNode list) {
        for (var v : list) if (value.equals(v.asText())) return true;
        return false;
    }

    private JsonNode resolvePath(Map<String, Object> params, String field) {
        if (field.isBlank()) return null;
        JsonNode node = JsonUtils.toNode(params);
        for (String key : field.replace("[", ".").replace("]", "").split("[.]")) {
            if (node == null) return null;
            node =
                    node.isArray() && key.matches("[0-9]+")
                            ? node.get(Integer.parseInt(key))
                            : node.get(key);
        }
        return node;
    }
}
