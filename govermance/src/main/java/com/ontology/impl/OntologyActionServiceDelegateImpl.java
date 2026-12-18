package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyActionServiceDelegate;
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
public class OntologyActionServiceDelegateImpl implements OntologyActionServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listActions(HttpContext context, String request) throws ServiceException {
        try {
            var map=jsonToMap(request);
            int page=getInt(map,"page",1), pageSize=getInt(map,"pageSize",20);
            String q=getStr(map,"q");
            String ontologyId=getOntologyIdByName(storage,getStr(map,"ontologyName"));
            var items=storage.listActions(ontologyId, q, page, pageSize);
            long total=storage.countActions(ontologyId, q);
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listActions 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String createAction(HttpContext context, String ontologyName, String actionJson) throws ServiceException {
        try {
            var item=fromJson(actionJson,Action.class);
            return successJson(storage.createAction(getOntologyIdByName(storage,ontologyName),item));
        } catch (Exception e) {
            return errorJson(500, "createAction 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getAction(HttpContext context, String actionName, String ontologyName) throws ServiceException {
        try {
            return found(storage.getAction(getActionIdByName(storage, actionName)),"Action");
        } catch (Exception e) {
            return errorJson(500, "getAction 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String updateAction(HttpContext context, String actionName, String actionJson, String ontologyName) throws ServiceException {
        try {
            var item=fromJson(actionJson,Action.class);
            return found(storage.updateAction(getActionIdByName(storage, actionName),item),"Action");
        } catch (Exception e) {
            return errorJson(500, "updateAction 调用失败 " + e.getMessage());
        }
    }

    @Override
    public void deleteAction(HttpContext context, String actionName, String ontologyName) throws ServiceException {
        storage.deleteAction(getActionIdByName(storage, actionName));
    }
}
