package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.SystemGraphServiceDelegate;
import com.ontology.graph.model.entity.TgConnectionConfig;
import com.ontology.graph.query.QueryParser;
import com.ontology.graph.service.SystemConfigService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Component
public class SystemGraphServiceDelegateImpl implements SystemGraphServiceDelegate {
    @Autowired private SystemConfigService system;

    @Override
    public String systemMeta(HttpContext context) throws ServiceException {
        try {
            return successJson(system.meta());
        } catch (Exception e) {
            return errorJson("systemMeta 失败 " + e.getMessage());
        }
    }

    @Override
    public String systemTugraphConfig(HttpContext context) throws ServiceException {
        try {
            return successJson(system.getConfig());
        } catch (Exception e) {
            return errorJson("systemTugraphConfig 失败 " + e.getMessage());
        }
    }

    @Override
    public String systemTugraphConfigUpdate(HttpContext context, String body)
            throws ServiceException {
        try {
            var req = fromJson(body, TgConnectionConfig.class);
            return successJson(system.updateConfig(req));
        } catch (Exception e) {
            return errorJson("systemTugraphConfigUpdate 失败 " + e.getMessage());
        }
    }

    @Override
    public String systemTestConnection(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, TgConnectionConfig.class);
            return successJson(system.testConnection(req));
        } catch (Exception e) {
            return errorJson("systemTestConnection 失败 " + e.getMessage());
        }
    }

    @Override
    public String systemGraphs(HttpContext context) throws ServiceException {
        try {
            return successJson(system.listGraphs());
        } catch (Exception e) {
            return errorJson("systemGraphs 失败 " + e.getMessage());
        }
    }

    @Override
    public String systemLabels(HttpContext context, String graph) throws ServiceException {
        try {
            return successJson(system.listLabels(QueryParser.first(graph, "default")));
        } catch (Exception e) {
            return errorJson("systemLabels 失败 " + e.getMessage());
        }
    }
}
