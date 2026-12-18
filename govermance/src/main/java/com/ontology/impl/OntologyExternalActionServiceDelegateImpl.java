package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyExternalActionServiceDelegate;
import com.ontology.bean.*;
import com.ontology.business.storage.*;
import com.ontology.common.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.ontology.impl.DelegateHelper.*;

@Component
@Lazy
public class OntologyExternalActionServiceDelegateImpl implements OntologyExternalActionServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listActionsForService(HttpContext context, String ontologyName, String category, String operation, String targetObject, String status, int page, int pageSize) throws ServiceException {
        try {
            String id=getOntologyIdByName(storage,ontologyName);
            var items=storage.listActionsForService(id,category,operation,targetObject,status,page,pageSize);
            long total=storage.countActionsForService(id,category,operation,targetObject,status);
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listActionsForService 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getActionForService(HttpContext context, String actionName, String ontologyName) throws ServiceException {
        try {
            return found(storage.getAction(getActionIdByName(storage,actionName)),"Action");
        } catch (Exception e) {
            return errorJson(500, "getActionForService 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getActionByNameForService(HttpContext context, String name, String ontologyName) throws ServiceException {
        try {
            return found(storage.getActionByName(name,getOntologyIdByName(storage,ontologyName)),"Action");
        } catch (Exception e) {
            return errorJson(500, "getActionByNameForService 调用失败 " + e.getMessage());
        }
    }
}
