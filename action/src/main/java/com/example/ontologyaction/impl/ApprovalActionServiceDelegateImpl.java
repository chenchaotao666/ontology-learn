package com.example.ontologyaction.impl;

import static com.example.ontologyaction.impl.ActionDelegateHelper.*;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontoactionservice.delegate.ApprovalActionServiceDelegate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Lazy
public class ApprovalActionServiceDelegateImpl implements ApprovalActionServiceDelegate {
    @Autowired private ApprovalService approvalService;
    @Autowired private ExecutionRecordRepository executionRepository;

    @Override
    public String listPendingApprovals(HttpContext context) throws ServiceException {
        try {
            return successJson(
                    executionRepository
                            .findAll(
                                    PageRequest.of(
                                            0, 100, Sort.by(Sort.Direction.DESC, "createdAt")))
                            .stream()
                            .filter(r -> r.getStatus() == ExecutionStatus.APPROVAL_WAIT)
                            .toList());
        } catch (Exception e) {
            return errorJson(500, "listPendingApprovals 失败 " + e.getMessage());
        }
    }

    @Override
    public String approveExecution(HttpContext context, String executionId)
            throws ServiceException {
        try {
            return successJson(approvalService.approve(executionId, operator(context)));
        } catch (Exception e) {
            return errorJson(500, "approveExecution 失败 " + e.getMessage());
        }
    }

    @Override
    public String rejectExecution(HttpContext context, String executionId, String body)
            throws ServiceException {
        try {
            return successJson(
                    approvalService.reject(
                            executionId,
                            operator(context),
                            getStr(jsonToMap(body), "reason", "rejected")));
        } catch (Exception e) {
            return errorJson(500, "rejectExecution 失败 " + e.getMessage());
        }
    }
}
