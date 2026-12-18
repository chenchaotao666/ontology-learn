package com.example.ontologyaction.action.repository;

import com.example.ontologyaction.action.entity.*;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    @Query(
            "select a from AuditLog a where (:actionCode is null or a.actionCode=:actionCode) and"
                + " (:executionId is null or a.executionId=:executionId) and (:event is null or"
                + " a.event=:event) and (:operator is null or a.operator=:operator) and (:from is"
                + " null or a.createdAt>=:from) and (:to is null or a.createdAt<=:to)")
    Page<AuditLog> search(
            @Param("actionCode") String actionCode,
            @Param("executionId") String executionId,
            @Param("event") String event,
            @Param("operator") String operator,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);
}
