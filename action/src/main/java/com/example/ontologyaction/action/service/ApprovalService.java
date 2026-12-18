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
public class ApprovalService {
    private final ExecutionRecordRepository repository;

    public boolean isApprovalRequired(ActionDefinition def) {
        return def != null && def.approvalRequired();
    }

    public ExecutionRecord approve(String executionId, String approver) {
        return decide(executionId, approver, ExecutionStatus.APPROVED, null);
    }

    public ExecutionRecord reject(String executionId, String approver, String reason) {
        return decide(executionId, approver, ExecutionStatus.REJECTED, reason);
    }

    private ExecutionRecord decide(String id, String user, ExecutionStatus status, String reason) {
        var r =
                repository
                        .findByExecutionId(id)
                        .orElseThrow(() -> new BizException(ResultCode.EXECUTION_NOT_FOUND));
        if (r.getStatus() != ExecutionStatus.APPROVAL_WAIT)
            throw new BizException(ResultCode.CONFLICT, "当前记录不处于待审批状态");
        r.setStatus(status);
        r.setApprovalStatus(status.name());
        r.setApprovalBy(user);
        r.setApprovalTime(LocalDateTime.now());
        if (status == ExecutionStatus.REJECTED) {
            r.setErrorMsg(reason);
            r.setEndTime(LocalDateTime.now());
        }
        return repository.save(r);
    }
}
