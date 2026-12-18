package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.executor.ExecutionResult;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@Service
public class RetryService {
    public ExecutionResult executeWithRetry(
            ActionDefinition def, Supplier<ExecutionResult> action) {
        JsonNode cfg = def.getRetryPolicy();
        int max = cfg == null ? 1 : Math.max(1, cfg.path("maxAttempts").asInt(1));
        for (int i = 1; ; i++) {
            var result = action.get();
            result.setAttemptCount(i);
            if (i >= max || !isRetryable(def, result)) return result;
            long delay =
                    computeBackoff(
                            cfg.path("initialBackoffMs").asLong(1000),
                            cfg.path("backoffMultiplier").asDouble(2),
                            cfg.path("maxBackoffMs").asLong(30000),
                            i);
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return result;
            }
        }
    }

    public boolean isRetryable(ActionDefinition def, ExecutionResult result) {
        var cfg = def.getRetryPolicy();
        if (result.isSuccess() || cfg == null || cfg.path("maxAttempts").asInt(1) <= 1)
            return false;
        if ("HTTP".equalsIgnoreCase(result.getType())) {
            if (result.getStatusCode() == null) return true;
            var codes = new HashSet<Integer>();
            cfg.path("retryOnHttpStatus").forEach(n -> codes.add(n.asInt()));
            if (codes.isEmpty()) codes.addAll(Set.of(500, 502, 503, 504));
            return codes.contains(result.getStatusCode());
        }
        return cfg.path("retryOnScriptFailure").asBoolean(true);
    }

    long computeBackoff(long initial, double multiplier, long maxBackoff, int attempt) {
        long capped =
                Math.min(
                        maxBackoff,
                        (long) (initial * Math.pow(multiplier, Math.max(0, attempt - 1))));
        return Math.max(
                1, capped + (long) (capped * ThreadLocalRandom.current().nextDouble(0, 0.2)));
    }
}
