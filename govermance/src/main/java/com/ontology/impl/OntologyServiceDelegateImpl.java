package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyServiceDelegate;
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
public class OntologyServiceDelegateImpl implements OntologyServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listOntologies(HttpContext context, String request) throws ServiceException {
        try {
            var map=jsonToMap(request);
            int page=getInt(map,"page",1), pageSize=getInt(map,"pageSize",20);
            String q=getStr(map,"q");
            var items=storage.listOntologies(q, getStr(map,"status"), getStr(map,"owner"), page, pageSize);
            long total=storage.countOntologies(q, getStr(map,"status"), getStr(map,"owner"));
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listOntologies 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String createOntology(HttpContext context, String ontologyJson) throws ServiceException {
        try {
            var item=fromJson(ontologyJson,Ontology.class);
            return successJson(storage.createOntology(item));
        } catch (Exception e) {
            return errorJson(500, "createOntology 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getOntology(HttpContext context, String ontologyName) throws ServiceException {
        try {
            return found(storage.getOntology(getOntologyIdByName(storage, ontologyName)),"Ontology");
        } catch (Exception e) {
            return errorJson(500, "getOntology 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String updateOntology(HttpContext context, String ontologyName, String ontologyJson) throws ServiceException {
        try {
            var item=fromJson(ontologyJson,Ontology.class);
            return found(storage.updateOntology(getOntologyIdByName(storage, ontologyName),item),"Ontology");
        } catch (Exception e) {
            return errorJson(500, "updateOntology 调用失败 " + e.getMessage());
        }
    }

    @Override
    public void deleteOntology(HttpContext context, String ontologyName, boolean hard) throws ServiceException {
        storage.deleteOntology(getOntologyIdByName(storage, ontologyName),hard);
    }

    @Override
    public String getStats(HttpContext context) throws ServiceException {
        try {
            return successJson(storage.getStats());
        } catch (Exception e) {
            return errorJson(500, "getStats 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String exportOntologyZip(HttpContext context, String ontologyName) throws ServiceException {
        try {
            return successJson(Base64.getEncoder().encodeToString(storage.exportOntologyZip(getOntologyIdByName(storage, ontologyName))));
        } catch (Exception e) {
            return errorJson(500, "exportOntologyZip 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String importOntologyJson(HttpContext context) throws ServiceException {
        try {
            return successJson(storage.importOntologyJson(context.getHttpServletRequest().getInputStream().readAllBytes()));
        } catch (Exception e) {
            return errorJson(500, "importOntologyJson 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String importOntologyZip(HttpContext context) throws ServiceException {
        try {
            return successJson(storage.importOntologyZip(context.getHttpServletRequest().getInputStream().readAllBytes()));
        } catch (Exception e) {
            return errorJson(500, "importOntologyZip 调用失败 " + e.getMessage());
        }
    }
}
