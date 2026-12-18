package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.SubgraphGraphServiceDelegate;
import com.ontology.graph.model.dto.RenderQueryRequest;
import com.ontology.graph.service.Render2TgService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Component
public class SubgraphGraphServiceDelegateImpl implements SubgraphGraphServiceDelegate {
    @Autowired private Render2TgService render;

    @Override
    public String subgraphQuery(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, RenderQueryRequest.class);
            return successJson(render.query(req));
        } catch (Exception e) {
            return errorJson("subgraphQuery 失败 " + e.getMessage());
        }
    }

    @Override
    public String subgraphTranslate(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, RenderQueryRequest.class);
            return successJson(render.translateOnly(req));
        } catch (Exception e) {
            return errorJson("subgraphTranslate 失败 " + e.getMessage());
        }
    }
}
