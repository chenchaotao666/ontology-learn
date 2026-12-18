package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.ActionDefinition;

import java.util.Map;

public interface ActionExecutor {
    ExecutionResult execute(ActionDefinition def, Map<String, Object> params);

    default boolean supports(ActionDefinition def) {
        return true;
    }
}
