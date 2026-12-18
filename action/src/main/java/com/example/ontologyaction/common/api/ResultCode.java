package com.example.ontologyaction.common.api;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ResultCode {
    SUCCESS(0, "success"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未认证或凭证无效"),
    FORBIDDEN(403, "无权限执行该操作"),
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "资源状态冲突"),
    INTERNAL_ERROR(500, "服务器内部错误"),
    ACTION_NOT_FOUND(1001, "动作定义不存在"),
    ACTION_NOT_ENABLED(1002, "动作定义未启用，不可执行"),
    ACTION_ALREADY_EXISTS(1003, "动作编码已存在"),
    PARAM_VALIDATION_FAILED(1004, "参数校验失败"),
    PERMISSION_DENIED(1005, "权限不足"),
    PRECONDITION_FAILED(1006, "前置条件不满足"),
    APPROVAL_REQUIRED(1007, "需要审批确认"),
    IDEMPOTENCY_CONFLICT(1008, "幂等冲突，相同请求正在执行中"),
    EXECUTION_FAILED(1009, "执行失败"),
    EXECUTION_NOT_FOUND(1010, "执行记录不存在"),
    SCRIPT_SANDBOX_ERROR(1011, "脚本沙箱执行异常"),
    INVALID_ACTION_TYPE(1012, "不支持的动作类型"),
    VALIDATION_ERROR(1013, "定义配置不合法"),
    REMOTE_SERVICE_ERROR(1014, "远程本体服务调用失败");

    private final int code;
    private final String message;
}
