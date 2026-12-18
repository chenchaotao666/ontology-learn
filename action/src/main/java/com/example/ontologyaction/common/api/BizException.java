package com.example.ontologyaction.common.api;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {
    private final int code;

    public BizException(ResultCode rc) {
        this(rc, rc.getMessage());
    }

    public BizException(ResultCode rc, String message) {
        this(rc.getCode(), message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
