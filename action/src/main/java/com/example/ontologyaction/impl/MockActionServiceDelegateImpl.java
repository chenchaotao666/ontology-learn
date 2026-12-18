package com.example.ontologyaction.impl;

import static com.example.ontologyaction.impl.ActionDelegateHelper.*;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.executor.MockActionExecutor;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontoactionservice.delegate.MockActionServiceDelegate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Lazy
public class MockActionServiceDelegateImpl implements MockActionServiceDelegate {
    @Autowired private MockActionExecutor mockExecutor;

    @Override
    public String mockCases(HttpContext context) throws ServiceException {
        try {
            return successJson(mockExecutor.availableCases());
        } catch (Exception e) {
            return errorJson(500, "mockCases 失败 " + e.getMessage());
        }
    }

    @Override
    public String mockActions(HttpContext context) throws ServiceException {
        try {
            return successJson(mockExecutor.availableActions());
        } catch (Exception e) {
            return errorJson(500, "mockActions 失败 " + e.getMessage());
        }
    }

    @Override
    public String mockTargetRefs(HttpContext context, String action, String caseId)
            throws ServiceException {
        try {
            return successJson(
                    blankToNull(caseId) == null
                            ? Set.of()
                            : mockExecutor.targetRefsOf(caseId, action));
        } catch (Exception e) {
            return errorJson(500, "mockTargetRefs 失败 " + e.getMessage());
        }
    }

    @Override
    public String mockExecute(HttpContext context, String body) throws ServiceException {
        try {
            var m = jsonToMap(body);
            return successJson(
                    mockExecutor.lookup(
                            getStr(m, "case_id", getStr(m, "caseId")),
                            getStr(m, "action"),
                            getStr(m, "target_ref", getStr(m, "targetRef", getStr(m, "target")))));
        } catch (Exception e) {
            return errorJson(500, "mockExecute 失败 " + e.getMessage());
        }
    }

    @Override
    public String demoEcho(HttpContext context, String body) throws ServiceException {
        try {
            return successJson(jsonToMap(body));
        } catch (Exception e) {
            return errorJson(500, "demoEcho 失败 " + e.getMessage());
        }
    }

    @Override
    public String demoPing(HttpContext context) throws ServiceException {
        try {
            return successJson("pong");
        } catch (Exception e) {
            return errorJson(500, "demoPing 失败 " + e.getMessage());
        }
    }
}
