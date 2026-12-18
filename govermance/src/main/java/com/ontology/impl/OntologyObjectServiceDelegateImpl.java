package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyObjectServiceDelegate;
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
public class OntologyObjectServiceDelegateImpl implements OntologyObjectServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listObjects(HttpContext context, String request) throws ServiceException {
        try {
            var map=jsonToMap(request);
            int page=getInt(map,"page",1), pageSize=getInt(map,"pageSize",20);
            String q=getStr(map,"q");
            String ontologyId=getOntologyIdByName(storage,getStr(map,"ontologyName"));
            var items=storage.listObjects(ontologyId, q, page, pageSize);
            long total=storage.countObjects(ontologyId, q);
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listObjects 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String createObject(HttpContext context, String ontologyName, String objectJson) throws ServiceException {
        try {
            var item=fromJson(objectJson,OntologyObject.class);
            return successJson(storage.createObject(getOntologyIdByName(storage,ontologyName),item));
        } catch (Exception e) {
            return errorJson(500, "createObject 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getObject(HttpContext context, String objectName, String ontologyName) throws ServiceException {
        try {
            return found(storage.getObject(getObjectIdByName(storage, objectName)),"Object");
        } catch (Exception e) {
            return errorJson(500, "getObject 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String updateObject(HttpContext context, String objectName, String objectJson, String ontologyName) throws ServiceException {
        try {
            var item=fromJson(objectJson,OntologyObject.class);
            return found(storage.updateObject(getObjectIdByName(storage, objectName),item),"Object");
        } catch (Exception e) {
            return errorJson(500, "updateObject 调用失败 " + e.getMessage());
        }
    }

    @Override
    public void deleteObject(HttpContext context, String objectName, String ontologyName) throws ServiceException {
        storage.deleteObject(getObjectIdByName(storage, objectName));
    }

    @Override
    public String getObjectFields(HttpContext context, String objectName, String ontologyName) throws ServiceException {
        try {
            return successJson(storage.getObjectFields(getObjectIdByName(storage, objectName)));
        } catch (Exception e) {
            return errorJson(500, "getObjectFields 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String addObjectFields(HttpContext context, String objectName, String fieldsJson, String ontologyName) throws ServiceException {
        try {
            List<Field> fields=new ArrayList<>();
            for (Object f:mapper().readValue(fieldsJson,List.class)) fields.add(OntologyStorageService.toEntity(f,Field.class));
            return successJson(storage.addFields(getObjectIdByName(storage, objectName),fields));
        } catch (Exception e) {
            return errorJson(500, "addObjectFields 调用失败 " + e.getMessage());
        }
    }
}
