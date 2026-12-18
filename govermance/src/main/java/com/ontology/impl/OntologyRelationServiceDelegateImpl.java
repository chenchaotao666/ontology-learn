package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyRelationServiceDelegate;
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
public class OntologyRelationServiceDelegateImpl implements OntologyRelationServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listRelations(HttpContext context, String request) throws ServiceException {
        try {
            var map=jsonToMap(request);
            int page=getInt(map,"page",1), pageSize=getInt(map,"pageSize",20);
            String q=getStr(map,"q");
            String ontologyId=getOntologyIdByName(storage,getStr(map,"ontologyName"));
            var items=storage.listRelations(ontologyId, q, getStr(map,"from"), getStr(map,"to"), page, pageSize);
            long total=storage.countRelations(ontologyId, q, getStr(map,"from"), getStr(map,"to"));
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listRelations 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String createRelation(HttpContext context, String ontologyName, String relationJson) throws ServiceException {
        try {
            var item=fromJson(relationJson,Relation.class);
            return successJson(storage.createRelation(getOntologyIdByName(storage,ontologyName),item));
        } catch (Exception e) {
            return errorJson(500, "createRelation 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getRelation(HttpContext context, String relationName, String ontologyName) throws ServiceException {
        try {
            return found(storage.getRelation(getRelationIdByName(storage, relationName)),"Relation");
        } catch (Exception e) {
            return errorJson(500, "getRelation 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String updateRelation(HttpContext context, String relationName, String relationJson, String ontologyName) throws ServiceException {
        try {
            var item=fromJson(relationJson,Relation.class);
            return found(storage.updateRelation(getRelationIdByName(storage, relationName),item),"Relation");
        } catch (Exception e) {
            return errorJson(500, "updateRelation 调用失败 " + e.getMessage());
        }
    }

    @Override
    public void deleteRelation(HttpContext context, String relationName, String ontologyName) throws ServiceException {
        storage.deleteRelation(getRelationIdByName(storage, relationName));
    }
}
