package com.example.ontologyaction.common.api;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> implements java.io.Serializable {
    private int code;
    private String message;
    private T data;

    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), "success", data);
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public static <T> Result<T> fail(ResultCode rc, String message) {
        return fail(rc.getCode(), message);
    }

    public static <T> Result<T> fail(ResultCode rc) {
        return fail(rc, rc.getMessage());
    }
}
