package com.dteontometadataservice.ontology.dao;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.suava.exception.ServiceExceptionManager;
import com.dteontometadataservice.ontology.constants.OntologyErrorCode;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;
import java.io.InputStream;

public final class JsonHelper {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .changeDefaultPropertyInclusion(i -> i.withValueInclusion(JsonInclude.Include.NON_NULL))
        .build();

    private JsonHelper() {}

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static Map<String,Object> loadResourceAsMap(String resourcePath) throws ServiceException {
        try (InputStream in = JsonHelper.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null) throw new IllegalArgumentException("mapping resource not found: " + resourcePath);
            return MAPPER.readValue(in, new TypeReference<Map<String,Object>>() {});
        } catch (Exception e) {
            throw ServiceExceptionManager.getInternalHostErrorException(OntologyErrorCode.MAPPING_RESOURCE_ERROR.getId(),
                new String[]{"load mapping resource failed: " + resourcePath + ", " + e.getMessage()});
        }
    }

    public static List<Map<String,String>> toListOfMap(String json) throws ServiceException {
        try {
            return MAPPER.readValue(json, new TypeReference<List<Map<String,String>>>() {});
        } catch (Exception e) {
            throw ServiceExceptionManager.getInternalHostErrorException(OntologyErrorCode.OPENSEARCH_ERROR.getId(),
                new String[]{"parse opensearch nodes failed: " + e.getMessage()});
        }
    }
}
