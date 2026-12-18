package com.example.ontologyaction.common.util;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;

public final class JsonUtils {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonUtils() {}

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            return null;
        }
    }

    public static JsonNode toNode(Object obj) {
        return MAPPER.valueToTree(obj);
    }

    public static JsonNode buildStructuredOutput(JsonNode schema, String rawOutput) {
        if (schema == null
                || !schema.path("properties").isObject()
                || rawOutput == null
                || rawOutput.isBlank()) return null;
        try {
            JsonNode raw = MAPPER.readTree(rawOutput);
            if (raw == null || !raw.isObject()) return null;
            ObjectNode out = MAPPER.createObjectNode();
            schema.path("properties")
                    .fieldNames()
                    .forEachRemaining(
                            name -> {
                                if (raw.hasNonNull(name)) out.set(name, raw.get(name));
                            });
            return out.isEmpty() ? null : out;
        } catch (Exception e) {
            return null;
        }
    }

    public static JsonNode trimExecutionResult(JsonNode node) {
        if (node == null || !node.isObject()) return node;
        ObjectNode obj = node.deepCopy();
        obj.remove("success");
        obj.remove("durationMs");
        obj.remove("attemptCount");
        if (!obj.hasNonNull("output")) obj.remove("output");
        return obj;
    }
}
