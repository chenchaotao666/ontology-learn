package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;

import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ExecutorFactory {
    private final Map<String, ActionExecutor> executorMap = new LinkedHashMap<>();

    public ExecutorFactory(List<ActionExecutor> executors) {
        for (var e : executors) executorMap.putIfAbsent(resolveType(e).name(), e);
    }

    private ExecutorType resolveType(ActionExecutor e) {
        if (e instanceof ScriptActionExecutor) return ExecutorType.SCRIPT;
        if (e instanceof HttpActionExecutor) return ExecutorType.REMOTE_HTTP;
        if (e instanceof NetmasterCliExecutor) return ExecutorType.NETMASTER_CLI;
        if (e instanceof MessageQueueExecutor) return ExecutorType.MESSAGE_QUEUE;
        if (e instanceof MockActionExecutor) return ExecutorType.MOCK;
        throw new IllegalStateException("未注册的执行器 " + e.getClass());
    }

    public ActionExecutor get(ActionDefinition def) {
        var type = def.executorType();
        if (type == null || !executorMap.containsKey(type.name()))
            throw new BizException(ResultCode.INVALID_ACTION_TYPE, "未配置对应执行器 " + type);
        return executorMap.get(type.name());
    }
}
