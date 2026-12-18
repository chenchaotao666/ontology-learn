package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.ObjectGraphServiceDelegate;
import com.ontology.graph.model.dto.ObjectQueryBatchRequest;
import com.ontology.graph.model.dto.ObjectQueryBatchRequestV2;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.ObjectQueryRequestV2;
import com.ontology.graph.service.ObjectMappingService;
import com.ontology.graph.service.ObjectQueryService;
import com.ontology.graph.service.ObjectQueryServiceV2;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.Map;

@Lazy
@Component
public class ObjectGraphServiceDelegateImpl implements ObjectGraphServiceDelegate {
    @Autowired private ObjectQueryService objects;
    @Autowired private ObjectQueryServiceV2 v2;
    @Autowired private ObjectMappingService mappings;

    @Override
    public String objectSelectors(HttpContext context) throws ServiceException {
        try {
            return successJson(objects.selectors());
        } catch (Exception e) {
            return errorJson("objectSelectors 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectQuery(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ObjectQueryRequest.class);
            return successJson(objects.query(req));
        } catch (Exception e) {
            return errorJson("objectQuery 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectQueryBatch(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ObjectQueryBatchRequest.class);
            return successJson(objects.batchQuery(req));
        } catch (Exception e) {
            return errorJson("objectQueryBatch 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectQueryV2(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ObjectQueryRequestV2.class);
            return successJson(v2.queryV2(req, getHeader(context, "xx-forward-site")));
        } catch (Exception e) {
            return errorJson("objectQueryV2 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectQueryBatchV2(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, ObjectQueryBatchRequestV2.class);
            return successJson(v2.batchQueryV2(req, getHeader(context, "xx-forward-site")));
        } catch (Exception e) {
            return errorJson("objectQueryBatchV2 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectInstantiate(HttpContext context, String body) throws ServiceException {
        try {
            return successJson(objects.instantiate(getStr(jsonToMap(body), "objectName")));
        } catch (Exception e) {
            return errorJson("objectInstantiate 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectOntologyGraph(
            HttpContext context, String objectName, int depth, String direction)
            throws ServiceException {
        try {
            return successJson(objects.ontologyGraph(objectName, depth, direction));
        } catch (Exception e) {
            return errorJson("objectOntologyGraph 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectInfo(HttpContext context, String objectName) throws ServiceException {
        try {
            return successJson(objects.objectInfo(objectName));
        } catch (Exception e) {
            return errorJson("objectInfo 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectOntologyInstanceGraph(
            HttpContext context, String ontologyName, int perClass, int perReg)
            throws ServiceException {
        try {
            return successJson(objects.ontologyInstanceGraph(ontologyName, perClass, perReg));
        } catch (Exception e) {
            return errorJson("objectOntologyInstanceGraph 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectMappingSummary(HttpContext context) throws ServiceException {
        try {
            return successJson(mappings.summary());
        } catch (Exception e) {
            return errorJson("objectMappingSummary 失败 " + e.getMessage());
        }
    }

    @Override
    public String objectMappingReload(HttpContext context) throws ServiceException {
        try {
            return successJson(Map.of("message", "刷新成功", "objectCount", objects.refresh()));
        } catch (Exception e) {
            return errorJson("objectMappingReload 失败 " + e.getMessage());
        }
    }
}
