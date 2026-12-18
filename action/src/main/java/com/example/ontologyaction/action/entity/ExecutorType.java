package com.example.ontologyaction.action.entity;

public enum ExecutorType {
    SCRIPT,
    REMOTE_HTTP,
    NETMASTER_CLI,
    MESSAGE_QUEUE,
    WORKFLOW,
    MOCK;

    public static ExecutorType of(String s) {
        if (s == null || s.isBlank()) throw new IllegalArgumentException("执行器类型不能为空");
        return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT));
    }
}
