package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class ApiResponse<T> {
    private boolean success;
    private String message;
    private T data;
    private Map<String, Object> meta = new LinkedHashMap<>();

    public static <T> ApiResponse<T> ok(T data) {
        return ok(data, "success");
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        var r = new ApiResponse<T>();
        r.success = true;
        r.data = data;
        r.message = message;
        return r;
    }

    public static <T> ApiResponse<T> error(String message) {
        var r = new ApiResponse<T>();
        r.message = message;
        return r;
    }
}
