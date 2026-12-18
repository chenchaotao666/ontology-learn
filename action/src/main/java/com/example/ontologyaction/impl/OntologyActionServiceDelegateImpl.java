package com.example.ontologyaction.impl;

import static com.example.ontologyaction.impl.ActionDelegateHelper.*;

import com.example.ontologyaction.action.dto.*;
import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.action.service.*;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontoactionservice.delegate.OntologyActionServiceDelegate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Lazy
public class OntologyActionServiceDelegateImpl implements OntologyActionServiceDelegate {
    @Autowired private ActionDefinitionService definitionService;

    @Override
    public String listOntologies(HttpContext context, String keyword) throws ServiceException {
        try {
            return successJson(definitionService.listRemoteOntologies(keyword));
        } catch (Exception e) {
            return errorJson(500, "listOntologies 失败 " + e.getMessage());
        }
    }

    @Override
    public String getOntology(HttpContext context, String id) throws ServiceException {
        try {
            return successJson(definitionService.getRemoteOntologyDetail(id));
        } catch (Exception e) {
            return errorJson(500, "getOntology 失败 " + e.getMessage());
        }
    }

    @Override
    public String listOntologyActions(HttpContext context, String oid) throws ServiceException {
        try {
            return successJson(definitionService.listOntologyActions(oid));
        } catch (Exception e) {
            return errorJson(500, "listOntologyActions 失败 " + e.getMessage());
        }
    }

    @Override
    public String getAction(HttpContext context, String actionId) throws ServiceException {
        try {
            return successJson(definitionService.getRemoteActionDetail(actionId));
        } catch (Exception e) {
            return errorJson(500, "getAction 失败 " + e.getMessage());
        }
    }

    @Override
    public String listActionsCompat(HttpContext context, String keyword) throws ServiceException {
        try {
            return successJson(definitionService.listRemoteOntologies(keyword));
        } catch (Exception e) {
            return errorJson(500, "listActionsCompat 失败 " + e.getMessage());
        }
    }
}
