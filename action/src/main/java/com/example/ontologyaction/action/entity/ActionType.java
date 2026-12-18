package com.example.ontologyaction.action.entity;

import com.example.ontologyaction.common.api.*;

public enum ActionType {
    SCRIPT("脚本"),
    HTTP("HTTP调用");

    private final String label;

    ActionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ActionType of(String name) {
        if (name == null) return null;
        for (var v : values()) if (v.name().equalsIgnoreCase(name.trim())) return v;
        throw new BizException(ResultCode.INVALID_ACTION_TYPE, "未知ActionType " + name);
    }
}
