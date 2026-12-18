package com.example.ontologyaction.action.repository;

import com.example.ontologyaction.action.entity.*;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface ExecutionRecordRepository extends JpaRepository<ExecutionRecord, Long> {
    Optional<ExecutionRecord> findByExecutionId(String executionId);

    Optional<ExecutionRecord> findFirstByIdempotencyKeyOrderByCreatedAtDesc(String idempotencyKey);

    List<ExecutionRecord> findByIdempotencyKeyAndCreatedAtAfter(
            String idempotencyKey, LocalDateTime after);

    @Query(
            "select e from ExecutionRecord e where (:actionCode is null or"
                + " e.actionCode=:actionCode) and (:status is null or e.status=:status) and"
                + " (:operator is null or e.operator=:operator) and (:executionId is null or"
                + " e.executionId=:executionId)")
    Page<ExecutionRecord> search(
            @Param("actionCode") String actionCode,
            @Param("status") ExecutionStatus status,
            @Param("operator") String operator,
            @Param("executionId") String executionId,
            Pageable pageable);

    @Query(
            "select e from ExecutionRecord e where e.actionCode=:actionCode and"
                + " e.idempotencyKey=:key")
    List<ExecutionRecord> findByActionAndIdempotencyKey(
            @Param("actionCode") String actionCode, @Param("key") String key);
}
