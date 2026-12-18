package com.example.ontologyaction.action.entity;

import com.example.ontologyaction.common.api.*;

public enum ExecutionStatus {
    PENDING("待执行"),
    APPROVAL_WAIT("待审批"),
    APPROVED("已批准"),
    REJECTED("已拒绝"),
    RUNNING("执行中"),
    RETRYING("重试中"),
    SUCCESS("成功"),
    FAILED("失败"),
    TIMEOUT("超时"),
    SKIPPED("已跳过");

    private final String label;

    ExecutionStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isTerminal() {
        return this == SUCCESS
                || this == FAILED
                || this == TIMEOUT
                || this == REJECTED
                || this == SKIPPED;
    }
}
