package com.dteontometadataservice.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontometadataservice.delegate.DteOntoMetaDataHealthCheckServiceDelegate;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Lazy;


@Component
@Lazy
public class DteOntoMetaDataHealthCheckServiceDelegateImpl implements DteOntoMetaDataHealthCheckServiceDelegate {
    public static final int HTTP_RESPONSE_SUCCESS_CODE = 200;

    @Override
    public void healthCheck(HttpContext context) {
        context.setResponseStatus(HTTP_RESPONSE_SUCCESS_CODE);
    }
}
