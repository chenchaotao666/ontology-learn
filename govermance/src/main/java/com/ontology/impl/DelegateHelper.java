package com.ontology.impl;

import com.ontology.bean.*;
import com.ontology.business.storage.OntologyStorageService;
import com.ontology.common.ApiResponse;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;

public class DelegateHelper {
    private static final JsonMapper MAPPER=OntologyStorageService.JSON;

    public static JsonMapper mapper() { return MAPPER; }

    public static String toJson(Object obj) { return MAPPER.writeValueAsString(obj); }

    public static <T> T fromJson(String json,Class<T> type) {
        return OntologyStorageService.toEntity(MAPPER.readValue(json,Object.class),type);
    }

    @SuppressWarnings("unchecked")
    public static Map<String,Object> jsonToMap(String json) {
        return MAPPER.readValue(json,Map.class);
    }

    public static String successJson(Object data) { return toJson(ApiResponse.success(data)); }

    public static String errorJson(int code,String message) { return toJson(ApiResponse.error(code,message)); }

    public static String found(Object obj,String type) {
        return obj==null ? errorJson(404,type+" not found") : successJson(obj);
    }

    public static String getOntologyIdByName(OntologyStorageService storage,String name) {
        if (name==null || name.isEmpty()) return null;
        for (var o:storage.listOntologies(null,null,null,1,10000))
            if (name.equals(o.getName()) || name.equals(o.getDisplayName())) return o.getId();
        return name;
    }

    public static String getObjectIdByName(OntologyStorageService storage,String name) {
        if (name==null || name.isEmpty()) return null;
        for (var o:storage.listObjects(null,null,1,10000))
            if (name.equals(o.getName()) || name.equals(o.getDisplayName())) return o.getId();
        return name;
    }

    public static String getRelationIdByName(OntologyStorageService storage,String name) {
        if (name==null || name.isEmpty()) return null;
        for (var o:storage.listRelations(null,null,null,null,1,10000))
            if (name.equals(o.getName()) || name.equals(o.getDisplayName())) return o.getId();
        return name;
    }

    public static String getMetricIdByName(OntologyStorageService storage,String name) {
        if (name==null || name.isEmpty()) return null;
        for (var o:storage.listMetrics(null,null,1,10000))
            if (name.equals(o.getName()) || name.equals(o.getDisplayName())) return o.getId();
        return name;
    }

    public static String getActionIdByName(OntologyStorageService storage,String name) {
        if (name==null || name.isEmpty()) return null;
        for (var o:storage.listActions(null,null,1,10000))
            if (name.equals(o.getName()) || name.equals(o.getDisplayName())) return o.getId();
        return name;
    }

    public static String getRunbookIdByName(OntologyStorageService storage,String name) {
        if (name==null || name.isEmpty()) return null;
        for (var o:storage.listRunbooks(null,null,1,10000))
            if (name.equals(o.getName()) || name.equals(o.getDisplayName())) return o.getId();
        return name;
    }

    public static int getInt(Map<String,Object> map,String key,int fallback) {
        return map.get(key)==null ? fallback : Integer.parseInt(map.get(key).toString());
    }

    public static String getStr(Map<String,Object> map,String key) {
        return Objects.toString(map.get(key),null);
    }

    public static boolean getBool(Map<String,Object> map,String key,boolean fallback) {
        return map.get(key)==null ? fallback : Boolean.parseBoolean(map.get(key).toString());
    }

    public static List<String> getStrList(Map<String,Object> map,String key) {
        return map.get(key) instanceof List<?> l ? l.stream().map(String::valueOf).toList() : List.of();
    }
}
