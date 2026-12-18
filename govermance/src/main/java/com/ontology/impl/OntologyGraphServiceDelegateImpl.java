package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyGraphServiceDelegate;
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
public class OntologyGraphServiceDelegateImpl implements OntologyGraphServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String querySubgraph(HttpContext context, String request) throws ServiceException {
        try {
            var m=jsonToMap(request);
            String id=getOntologyIdByName(storage,getStr(m,"ontologyName"));
            var objects=getStrList(m,"objectList");
            if (objects.isEmpty()) return errorJson(400,"objectList不能为空");
            return successJson(storage.querySubgraph(id,getStr(m,"start"),getStr(m,"end"),objects,
                    getStr(m,"objectNameKeyword"),getBool(m,"includeSelfLoop",false)));
        } catch (Exception e) {
            return errorJson(500, "querySubgraph 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getSubgraphRelationDetail(HttpContext context, String request) throws ServiceException {
        try {
            var m=jsonToMap(request);
            String id=getOntologyIdByName(storage,getStr(m,"ontologyName"));
            var nodes=getStrList(m,"nodeList");
            if (nodes.isEmpty()) return errorJson(400,"nodeList不能为空");
            return successJson(storage.getSubgraphRelationDetail(id,nodes));
        } catch (Exception e) {
            return errorJson(500, "getSubgraphRelationDetail 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String queryMetricDimension(HttpContext context, String request) throws ServiceException {
        try {
            var m=jsonToMap(request);
            String id=getOntologyIdByName(storage,getStr(m,"ontologyName"));
            String metric=getStr(m,"metricName");
            if (metric==null || metric.isEmpty()) return errorJson(400,"metricName不能为空");
            return successJson(storage.queryMetricDimension(id,metric,getStr(m,"question"),getInt(m,"maxHops",1)));
        } catch (Exception e) {
            return errorJson(500, "queryMetricDimension 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getGraphData(HttpContext context, String ontologyName, String params) throws ServiceException {
        try {
            var m=jsonToMap(params);
            return successJson(storage.getGraphData(getOntologyIdByName(storage,ontologyName),(String)m.getOrDefault("nodeType","ontology"),
                    getStr(m,"nodeName"),getInt(m,"depth",1),(String)m.getOrDefault("direction","both"),getStr(m,"filterType")));
        } catch (Exception e) {
            return errorJson(500, "getGraphData 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getRelationGraph(HttpContext context, String ontologyName, String object, int depth, String direction) throws ServiceException {
        try {
            return successJson(storage.getRelationGraph(getOntologyIdByName(storage,ontologyName),object,depth,direction));
        } catch (Exception e) {
            return errorJson(500, "getRelationGraph 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String exploreObjectRelations(HttpContext context, String ontologyName, String objectName, int depth, String direction) throws ServiceException {
        try {
            return successJson(storage.exploreObjectRelations(getOntologyIdByName(storage,ontologyName),objectName,depth,direction));
        } catch (Exception e) {
            return errorJson(500, "exploreObjectRelations 调用失败 " + e.getMessage());
        }
    }
}
