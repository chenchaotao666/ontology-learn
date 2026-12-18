package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyFaultSubgraphServiceDelegate;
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
public class OntologyFaultSubgraphServiceDelegateImpl implements OntologyFaultSubgraphServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String queryDirectRelations(HttpContext context, String ontologyName, String params) throws ServiceException {
        try {
            return successJson(storage.queryDirectRelations(getOntologyIdByName(storage,ontologyName),jsonToMap(params)));
        } catch (Exception e) {
            return errorJson(500, "queryDirectRelations 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String queryFaultSubgraphExplore(HttpContext context, String ontologyName, String params) throws ServiceException {
        try {
            return successJson(storage.queryFaultSubgraphExplore(getOntologyIdByName(storage,ontologyName),jsonToMap(params)));
        } catch (Exception e) {
            return errorJson(500, "queryFaultSubgraphExplore 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String queryPathFind(HttpContext context, String ontologyName, String params) throws ServiceException {
        try {
            return successJson(storage.queryPathFind(getOntologyIdByName(storage,ontologyName),jsonToMap(params)));
        } catch (Exception e) {
            return errorJson(500, "queryPathFind 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String queryNeighbors(HttpContext context, String ontologyName, String params) throws ServiceException {
        try {
            return successJson(storage.queryNeighbors(getOntologyIdByName(storage,ontologyName),jsonToMap(params)));
        } catch (Exception e) {
            return errorJson(500, "queryNeighbors 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String queryFaultSubgraph(HttpContext context, String ontologyName, String queryType, String params) throws ServiceException {
        try {
            var map=jsonToMap(params);
            if (queryType==null) queryType=(String)map.getOrDefault("queryType","direct-relations");
            return successJson(storage.queryFaultSubgraph(getOntologyIdByName(storage,ontologyName),queryType,map));
        } catch (Exception e) {
            return errorJson(500, "queryFaultSubgraph 调用失败 " + e.getMessage());
        }
    }
}
