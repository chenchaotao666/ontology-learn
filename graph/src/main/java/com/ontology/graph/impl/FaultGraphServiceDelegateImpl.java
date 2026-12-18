package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.FaultGraphServiceDelegate;
import com.ontology.graph.model.dto.FaultGraphRequest;
import com.ontology.graph.service.FaultGraphService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Component
public class FaultGraphServiceDelegateImpl implements FaultGraphServiceDelegate {
    @Autowired private FaultGraphService fault;

    @Override
    public String faultInstantiate(
            HttpContext context, String body, String ontologyName, String instanceKey)
            throws ServiceException {
        try {
            var req = fromJson(body, FaultGraphRequest.class);
            return successJson(fault.instantiate(ontologyName, req, instanceKey));
        } catch (Exception e) {
            return errorJson("faultInstantiate 失败 " + e.getMessage());
        }
    }

    @Override
    public String faultDirectRelationsInstantiate(
            HttpContext context, String body, String ontologyName, String instanceKey)
            throws ServiceException {
        try {
            var req = fromJson(body, FaultGraphRequest.class);
            req.setQueryType("direct-relations");
            return successJson(fault.instantiate(ontologyName, req, instanceKey));
        } catch (Exception e) {
            return errorJson("faultDirectRelationsInstantiate 失败 " + e.getMessage());
        }
    }

    @Override
    public String faultSubgraphInstantiate(
            HttpContext context, String body, String ontologyName, String instanceKey)
            throws ServiceException {
        try {
            var req = fromJson(body, FaultGraphRequest.class);
            req.setQueryType("subgraph");
            return successJson(fault.instantiate(ontologyName, req, instanceKey));
        } catch (Exception e) {
            return errorJson("faultSubgraphInstantiate 失败 " + e.getMessage());
        }
    }

    @Override
    public String faultPathFindInstantiate(
            HttpContext context, String body, String ontologyName, String instanceKey)
            throws ServiceException {
        try {
            var req = fromJson(body, FaultGraphRequest.class);
            req.setQueryType("path-find");
            return successJson(fault.instantiate(ontologyName, req, instanceKey));
        } catch (Exception e) {
            return errorJson("faultPathFindInstantiate 失败 " + e.getMessage());
        }
    }

    @Override
    public String faultNeighborsInstantiate(
            HttpContext context, String body, String ontologyName, String instanceKey)
            throws ServiceException {
        try {
            var req = fromJson(body, FaultGraphRequest.class);
            req.setQueryType("neighbors");
            return successJson(fault.instantiate(ontologyName, req, instanceKey));
        } catch (Exception e) {
            return errorJson("faultNeighborsInstantiate 失败 " + e.getMessage());
        }
    }
}
