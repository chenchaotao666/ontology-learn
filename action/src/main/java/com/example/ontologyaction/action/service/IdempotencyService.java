package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class IdempotencyService {
    private final ExecutionRecordRepository repository;

    public static class Decision {
        public ExecutionRecord replay;
        public ExecutionRecord reuse;
        public boolean newRecord;

        public static Decision replay(ExecutionRecord r) {
            var d = new Decision();
            d.replay = r;
            return d;
        }

        public static Decision reuse(ExecutionRecord r) {
            var d = new Decision();
            d.reuse = r;
            return d;
        }

        public static Decision fresh() {
            var d = new Decision();
            d.newRecord = true;
            return d;
        }
    }

    public String resolveKey(ActionDefinition def, Map<String, Object> params, String callerKey) {
        return callerKey == null || callerKey.isBlank() ? null : def.getName() + ":" + callerKey;
    }

    public Decision decide(String key, long dedupWindowSec) {
        if (key == null || key.isBlank()) return Decision.fresh();
        var latest = repository.findFirstByIdempotencyKeyOrderByCreatedAtDesc(key).orElse(null);
        if (latest == null) return Decision.fresh();
        return switch (latest.getStatus()) {
            case PENDING, RUNNING, RETRYING, APPROVAL_WAIT ->
                    throw new BizException(ResultCode.IDEMPOTENCY_CONFLICT);
            case SUCCESS ->
                    latest.getCreatedAt() != null
                                    && latest.getCreatedAt()
                                            .isAfter(
                                                    LocalDateTime.now()
                                                            .minusSeconds(dedupWindowSec))
                            ? Decision.replay(latest)
                            : Decision.reuse(latest);
            default -> Decision.reuse(latest);
        };
    }
}
