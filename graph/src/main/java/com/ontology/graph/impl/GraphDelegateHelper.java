package com.ontology.graph.impl;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huawei.bsp.roa.common.HttpContext;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class GraphDelegateHelper {
    private static final ObjectMapper MAPPER =
            new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    public static String toJson(Object o) {
        try {
            return MAPPER.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    public static <T> T fromJson(String body, Class<T> type) {
        try {
            return MAPPER.readValue(body, type);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> jsonToMap(String body) {
        return fromJson(body, Map.class);
    }

    public static String successJson(Object data) {
        return successJson(data, "success");
    }

    public static String successJson(Object data, String message) {
        return envelope(true, message, data);
    }

    public static String errorJson(String message) {
        return envelope(false, message, null);
    }

    private static String envelope(boolean ok, String message, Object data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("success", ok);
        m.put("message", message);
        m.put("data", data);
        return toJson(m);
    }

    public static String getStr(Map<String, Object> m, String key) {
        return Objects.toString(m.get(key), null);
    }

    public static int getInt(Map<String, Object> m, String key, int fallback) {
        try {
            return Integer.parseInt(getStr(m, key));
        } catch (Exception e) {
            return fallback;
        }
    }

    public static boolean getBool(Map<String, Object> m, String key, boolean fallback) {
        return m.containsKey(key) ? Boolean.parseBoolean(getStr(m, key)) : fallback;
    }

    public static String readBody(HttpContext c) {
        try {
            return new String(
                    c.getHttpServletRequest().getInputStream().readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    public static String getHeader(HttpContext c, String name) {
        return c == null ? null : c.getHttpServletRequest().getHeader(name);
    }
}
