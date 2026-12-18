package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyRunbookServiceDelegate;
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
public class OntologyRunbookServiceDelegateImpl implements OntologyRunbookServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listRunbooks(HttpContext context, String request) throws ServiceException {
        try {
            var map=jsonToMap(request);
            int page=getInt(map,"page",1), pageSize=getInt(map,"pageSize",20);
            String q=getStr(map,"q");
            String ontologyId=getOntologyIdByName(storage,getStr(map,"ontologyName"));
            var items=storage.listRunbooks(ontologyId, q, page, pageSize);
            long total=storage.countRunbooks(ontologyId, q);
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listRunbooks 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String createRunbook(HttpContext context, String ontologyName, String runbookJson) throws ServiceException {
        try {
            var item=fromJson(runbookJson,Runbook.class);
            return successJson(storage.createRunbook(getOntologyIdByName(storage,ontologyName),item));
        } catch (Exception e) {
            return errorJson(500, "createRunbook 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getRunbook(HttpContext context, String runbookName, String ontologyName) throws ServiceException {
        try {
            return found(storage.getRunbook(getRunbookIdByName(storage, runbookName)),"Runbook");
        } catch (Exception e) {
            return errorJson(500, "getRunbook 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String updateRunbook(HttpContext context, String runbookName, String runbookJson, String ontologyName) throws ServiceException {
        try {
            var item=fromJson(runbookJson,Runbook.class);
            return found(storage.updateRunbook(getRunbookIdByName(storage, runbookName),item),"Runbook");
        } catch (Exception e) {
            return errorJson(500, "updateRunbook 调用失败 " + e.getMessage());
        }
    }

    @Override
    public void deleteRunbook(HttpContext context, String runbookName, String ontologyName) throws ServiceException {
        storage.deleteRunbook(getRunbookIdByName(storage, runbookName));
    }

    @Override
    public String getRunbookSteps(HttpContext context, String runbookName, String ontologyName) throws ServiceException {
        try {
            return successJson(storage.getRunbookSteps(getRunbookIdByName(storage, runbookName)));
        } catch (Exception e) {
            return errorJson(500, "getRunbookSteps 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String addRunbookStep(HttpContext context, String runbookName, String stepJson, String ontologyName) throws ServiceException {
        try {
            return successJson(storage.addRunbookStep(getRunbookIdByName(storage, runbookName),fromJson(stepJson,Step.class)));
        } catch (Exception e) {
            return errorJson(500, "addRunbookStep 调用失败 " + e.getMessage());
        }
    }
}
