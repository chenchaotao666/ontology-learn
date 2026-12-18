package com.example.ontologyaction.action.entity;

import com.example.ontologyaction.common.api.*;

public enum ActionStatus {
    DRAFT("草稿"),
    ENABLED("已启用"),
    DISABLED("已停用"),
    RETIRED("已下线");

    private final String label;

    ActionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ActionStatus of(String name) {
        if (name == null) return null;
        for (var v : values()) if (v.name().equalsIgnoreCase(name.trim())) return v;
        throw new BizException(ResultCode.INVALID_ACTION_TYPE, "未知ActionStatus " + name);
    }
}
