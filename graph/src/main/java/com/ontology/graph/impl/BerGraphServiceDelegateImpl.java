package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.BerGraphServiceDelegate;
import com.ontology.graph.model.dto.BerProxyRequest;
import com.ontology.graph.service.BerClient;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Component
public class BerGraphServiceDelegateImpl implements BerGraphServiceDelegate {
    @Autowired private BerClient ber;

    @Override
    public String berProxy(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, BerProxyRequest.class);
            return successJson(
                    ber.execute(
                            req.getPath(),
                            req.getMethod(),
                            req.getBody(),
                            getHeader(context, "xx-forward-site"),
                            req.getHeaders()));
        } catch (Exception e) {
            return errorJson("berProxy 失败 " + e.getMessage());
        }
    }
}
