package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyMetricServiceDelegate;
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
public class OntologyMetricServiceDelegateImpl implements OntologyMetricServiceDelegate {
    @Autowired private OntologyStorageService storage;

    @Override
    public String listMetrics(HttpContext context, String request) throws ServiceException {
        try {
            var map=jsonToMap(request);
            int page=getInt(map,"page",1), pageSize=getInt(map,"pageSize",20);
            String q=getStr(map,"q");
            String ontologyId=getOntologyIdByName(storage,getStr(map,"ontologyName"));
            var names=getStrList(map,"names");
            if (!names.isEmpty()) {
                var selected=storage.listMetricsByNames(ontologyId,names);
                return successJson(PageResult.of(selected,page,pageSize,selected.size()));
            }
            var items=storage.listMetrics(ontologyId, q, page, pageSize);
            long total=storage.countMetrics(ontologyId, q);
            return successJson(PageResult.of(items,page,pageSize,total));
        } catch (Exception e) {
            return errorJson(500, "listMetrics 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String createMetric(HttpContext context, String ontologyName, String metricJson) throws ServiceException {
        try {
            var item=fromJson(metricJson,Metric.class);
            return successJson(storage.createMetric(getOntologyIdByName(storage,ontologyName),item));
        } catch (Exception e) {
            return errorJson(500, "createMetric 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getMetric(HttpContext context, String metricName, String ontologyName) throws ServiceException {
        try {
            return found(storage.getMetric(getMetricIdByName(storage, metricName)),"Metric");
        } catch (Exception e) {
            return errorJson(500, "getMetric 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String updateMetric(HttpContext context, String metricName, String metricJson, String ontologyName) throws ServiceException {
        try {
            var item=fromJson(metricJson,Metric.class);
            return found(storage.updateMetric(getMetricIdByName(storage, metricName),item),"Metric");
        } catch (Exception e) {
            return errorJson(500, "updateMetric 调用失败 " + e.getMessage());
        }
    }

    @Override
    public void deleteMetric(HttpContext context, String metricName, String ontologyName) throws ServiceException {
        storage.deleteMetric(getMetricIdByName(storage, metricName));
    }
}
