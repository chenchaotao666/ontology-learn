package com.example.ontologyaction.impl;

import com.example.ontologyaction.common.api.Result;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huawei.bsp.roa.common.HttpContext;

import java.util.*;

public class ActionDelegateHelper {
    private static final ObjectMapper MAPPER =
            new ObjectMapper()
                    .registerModule(new JavaTimeModule())
                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON序列化失败", e);
        }
    }

    public static <T> T fromJson(String json, Class<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON反序列化失败", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> jsonToMap(String json) {
        return json == null || json.isBlank() ? new HashMap<>() : fromJson(json, Map.class);
    }

    public static String successJson(Object data) {
        return toJson(Result.ok(data));
    }

    public static String errorJson(int code, String message) {
        return toJson(Result.fail(code, message));
    }

    public static String getStr(Map<String, Object> m, String k) {
        return Objects.toString(m.get(k), null);
    }

    public static String getStr(Map<String, Object> m, String k, String fallback) {
        String s = getStr(m, k);
        return s == null || s.isBlank() ? fallback : s;
    }

    public static int getInt(Map<String, Object> m, String k, int fallback) {
        return m.get(k) == null ? fallback : Integer.parseInt(m.get(k).toString());
    }

    public static boolean getBool(Map<String, Object> m, String k, boolean fallback) {
        return m.get(k) == null ? fallback : Boolean.parseBoolean(m.get(k).toString());
    }

    public static List<String> getStrList(Map<String, Object> m, String k) {
        return m.get(k) instanceof List<?> l ? l.stream().map(String::valueOf).toList() : null;
    }

    public static String readBody(HttpContext context) {
        try (var in = context.getHttpServletRequest().getInputStream()) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    static String header(HttpContext context, String key) {
        try {
            return context.getHttpServletRequest().getHeader(key);
        } catch (Exception e) {
            return null;
        }
    }

    static String operator(HttpContext context) {
        String user = header(context, "X-User");
        return user == null || user.isBlank() ? "system" : user;
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
