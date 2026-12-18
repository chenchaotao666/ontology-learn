package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.MappingGraphServiceDelegate;
import com.ontology.graph.model.dto.MappingTestRequest;
import com.ontology.graph.service.DataMappingService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Component
public class MappingGraphServiceDelegateImpl implements MappingGraphServiceDelegate {
    @Autowired private DataMappingService mapping;

    @Override
    public String mappingTest(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, MappingTestRequest.class);
            return successJson(mapping.map(req));
        } catch (Exception e) {
            return errorJson("mappingTest 失败 " + e.getMessage());
        }
    }
}
