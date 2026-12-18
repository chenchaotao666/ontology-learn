package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologyDbtMappingServiceDelegate;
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
public class OntologyDbtMappingServiceDelegateImpl implements OntologyDbtMappingServiceDelegate {
    @Autowired private OntologyStorageService storage;
    @Autowired private DbtModelMappingService dbtMappingService;

    @Override
    public String convertFullToDbt(HttpContext context, String ontologyName) throws ServiceException {
        try {
            return successJson(dbtMappingService.convertOntologyToDbt(getOntologyIdByName(storage,ontologyName)));
        } catch (Exception e) {
            return errorJson(500, "convertFullToDbt 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String convertObjectsToDbt(HttpContext context, String ontologyName, String params) throws ServiceException {
        try {
            var names=getStrList(jsonToMap(params),"objectNames");
            if (names.isEmpty()) return errorJson(400,"objectNames不能为空");
            return successJson(dbtMappingService.convertObjectsToDbt(getOntologyIdByName(storage,ontologyName),names));
        } catch (Exception e) {
            return errorJson(500, "convertObjectsToDbt 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String convertSampleToDbt(HttpContext context) throws ServiceException {
        try {
            return successJson(dbtMappingService.convertSample());
        } catch (Exception e) {
            return errorJson(500, "convertSampleToDbt 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String convertInputToDbt(HttpContext context, String inputJson) throws ServiceException {
        try {
            return successJson(dbtMappingService.convertFromInput(jsonToMap(inputJson)));
        } catch (Exception e) {
            return errorJson(500, "convertInputToDbt 调用失败 " + e.getMessage());
        }
    }
}
