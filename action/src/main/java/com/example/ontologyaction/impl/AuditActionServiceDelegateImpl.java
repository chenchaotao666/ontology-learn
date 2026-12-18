package com.example.ontologyaction.impl;

import static com.example.ontologyaction.impl.ActionDelegateHelper.*;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontoactionservice.delegate.AuditActionServiceDelegate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Lazy
public class AuditActionServiceDelegateImpl implements AuditActionServiceDelegate {
    @Autowired private AuditLogRepository auditLogRepository;

    private java.time.LocalDateTime parseDateTime(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return java.time.LocalDateTime.parse(s.replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String searchAudits(
            HttpContext context,
            String actionCode,
            String executionId,
            String event,
            String operator,
            String from,
            String to,
            int page,
            int size)
            throws ServiceException {
        try {
            return successJson(
                    auditLogRepository.search(
                            blankToNull(actionCode),
                            blankToNull(executionId),
                            blankToNull(event),
                            blankToNull(operator),
                            parseDateTime(from),
                            parseDateTime(to),
                            PageRequest.of(
                                    Math.max(0, page),
                                    size <= 0 ? 20 : Math.min(100, size),
                                    Sort.by(Sort.Direction.DESC, "createdAt"))));
        } catch (Exception e) {
            return errorJson(500, "searchAudits 失败 " + e.getMessage());
        }
    }
}
