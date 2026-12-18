package com.dteontometadataservice.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontometadataservice.delegate.K8sSaTokenServiceDelegate;
import org.springframework.stereotype.Component;
import com.huawei.cloudsop.dteontometadataservice.model.InjectResult;
import com.huawei.cloudsop.odae.common.k8s.apiservice.SaTokenHelper;

@Component
public class K8sSaTokenServiceDelegateImpl implements K8sSaTokenServiceDelegate {
    @Override
    public InjectResult inject(HttpContext context, String injectInfo) {
        SaTokenHelper.SaTokenInjectResultModel model = SaTokenHelper.inject(injectInfo);
        InjectResult result = new InjectResult();
        result.setRetCode(model.getRetCode());
        result.setDetail(model.getRetDetail());
        return result;
    }
}
