package com.dteontometadataservice.ontology.impl;

import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;

public class SemanticDelegateHelper {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String toJson(Object obj) {
        return MAPPER.writeValueAsString(obj);
    }

    @SuppressWarnings("unchecked")
    public static Map<String,Object> jsonToMap(String json) {
        return MAPPER.readValue(json, Map.class);
    }

    public static String successJson(Object data) {
        Map<String,Object> resp = new LinkedHashMap<>();
        resp.put("code", 200);
        resp.put("message", "success");
        resp.put("data", data);
        return toJson(resp);
    }

    public static String errorJson(int code, String message) {
        return toJson(Map.of("code", code, "message", message));
    }

    public static String dataJson(Object data) {
        return successJson(data);
    }

    public static String getStr(Map<String,Object> map, String key) {
        return getStr(map, key, null);
    }

    public static String getStr(Map<String,Object> map, String key, String defaultValue) {
        return Objects.toString(map.get(key), defaultValue);
    }

    public static boolean getBool(Map<String,Object> map, String key, boolean defaultValue) {
        Object v = map.get(key);
        return v != null ? Boolean.parseBoolean(v.toString()) : defaultValue;
    }
}
