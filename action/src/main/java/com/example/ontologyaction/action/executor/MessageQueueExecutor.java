package com.example.ontologyaction.action.executor;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.common.api.*;

import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class MessageQueueExecutor implements ActionExecutor {
    @Override
    public ExecutionResult execute(ActionDefinition def, Map<String, Object> params) {
        String queue =
                def.getExecutor() == null ? "" : def.getExecutor().path("queueName").asText("");
        return ExecutionResult.builder()
                .type("MESSAGE_QUEUE")
                .success(false)
                .message("消息队列执行器尚未接入真实队列，无法执行 " + queue)
                .build();
    }
}
