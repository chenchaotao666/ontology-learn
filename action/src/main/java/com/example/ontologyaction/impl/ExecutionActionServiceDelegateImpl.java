package com.example.ontologyaction.impl;

import static com.example.ontologyaction.impl.ActionDelegateHelper.*;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontoactionservice.delegate.ExecutionActionServiceDelegate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Lazy
public class ExecutionActionServiceDelegateImpl implements ExecutionActionServiceDelegate {
    @Autowired private ExecutionOrchestrator orchestrator;
    @Autowired private ExecutionRecordRepository executionRepository;

    @Override
    public String executeAction(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ExecuteRequest.class);
            String auth = header(context, "Authorization");
            String user =
                    auth != null && auth.startsWith("Bearer ") ? "token_user" : operator(context);
            String forwarded = blankToNull(header(context, "X-Forwarded-For"));
            String ip =
                    forwarded == null
                            ? context.getHttpServletRequest().getRemoteAddr()
                            : forwarded.split(",")[0].trim();
            return successJson(orchestrator.execute(req, user, ip));
        } catch (Exception e) {
            return errorJson(500, "executeAction 失败 " + e.getMessage());
        }
    }

    @Override
    public String executeTempScript(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ExecuteRequest.class);
            String auth = header(context, "Authorization");
            String user =
                    auth != null && auth.startsWith("Bearer ") ? "token_user" : operator(context);
            String forwarded = blankToNull(header(context, "X-Forwarded-For"));
            String ip =
                    forwarded == null
                            ? context.getHttpServletRequest().getRemoteAddr()
                            : forwarded.split(",")[0].trim();
            return successJson(orchestrator.execute(req, user, ip));
        } catch (Exception e) {
            return errorJson(500, "executeTempScript 失败 " + e.getMessage());
        }
    }

    @Override
    public String executeTempHttp(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ExecuteRequest.class);
            String auth = header(context, "Authorization");
            String user =
                    auth != null && auth.startsWith("Bearer ") ? "token_user" : operator(context);
            String forwarded = blankToNull(header(context, "X-Forwarded-For"));
            String ip =
                    forwarded == null
                            ? context.getHttpServletRequest().getRemoteAddr()
                            : forwarded.split(",")[0].trim();
            return successJson(orchestrator.execute(req, user, ip));
        } catch (Exception e) {
            return errorJson(500, "executeTempHttp 失败 " + e.getMessage());
        }
    }

    @Override
    public String listExecutions(
            HttpContext context,
            String actionCode,
            String status,
            String operator,
            int page,
            int size)
            throws ServiceException {
        try {
            ExecutionStatus st =
                    blankToNull(status) == null
                            ? null
                            : ExecutionStatus.valueOf(status.toUpperCase(Locale.ROOT));
            return successJson(
                    executionRepository.search(
                            blankToNull(actionCode),
                            st,
                            blankToNull(operator),
                            null,
                            PageRequest.of(
                                    Math.max(page, 0),
                                    size <= 0 ? 20 : Math.min(size, 100),
                                    Sort.by(Sort.Direction.DESC, "startTime"))));
        } catch (Exception e) {
            return errorJson(500, "listExecutions 失败 " + e.getMessage());
        }
    }

    @Override
    public String getExecution(HttpContext context, String executionId) throws ServiceException {
        try {
            var r = executionRepository.findByExecutionId(executionId).orElse(null);
            return r == null
                    ? errorJson(404, "执行记录不存在 " + executionId)
                    : successJson(ExecutionDetailVO.from(r));
        } catch (Exception e) {
            return errorJson(500, "getExecution 失败 " + e.getMessage());
        }
    }
}
