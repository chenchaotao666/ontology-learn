package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.GraphQueryServiceDelegate;
import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.query.QueryParser;
import com.ontology.graph.query.QueryService;
import com.ontology.graph.service.SystemConfigService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Lazy
@Component
public class GraphQueryServiceDelegateImpl implements GraphQueryServiceDelegate {
    @Autowired private QueryService query;
    @Autowired private SystemConfigService system;

    @Override
    public String graphQuery(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, GraphQueryRequest.class);
            return successJson(query.execute(req));
        } catch (Exception e) {
            return errorJson("graphQuery 失败 " + e.getMessage());
        }
    }

    @Override
    public String graphDirectRelations(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, GraphQueryRequest.class);
            if (req.getQueryType() == null || req.getQueryType().isBlank())
                req.setQueryType("DIRECT_RELATIONS");
            return successJson(query.execute(req));
        } catch (Exception e) {
            return errorJson("graphDirectRelations 失败 " + e.getMessage());
        }
    }

    @Override
    public String graphSubgraph(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, GraphQueryRequest.class);
            if (req.getQueryType() == null || req.getQueryType().isBlank())
                req.setQueryType("SUBGRAPH");
            return successJson(query.execute(req));
        } catch (Exception e) {
            return errorJson("graphSubgraph 失败 " + e.getMessage());
        }
    }

    @Override
    public String graphPath(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, GraphQueryRequest.class);
            if (req.getQueryType() == null || req.getQueryType().isBlank())
                req.setQueryType("PATH");
            return successJson(query.execute(req));
        } catch (Exception e) {
            return errorJson("graphPath 失败 " + e.getMessage());
        }
    }

    @Override
    public String graphNeighbors(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, GraphQueryRequest.class);
            if (req.getQueryType() == null || req.getQueryType().isBlank())
                req.setQueryType("NEIGHBORS");
            return successJson(query.execute(req));
        } catch (Exception e) {
            return errorJson("graphNeighbors 失败 " + e.getMessage());
        }
    }

    @Override
    public String graphQueryMeta(HttpContext context) throws ServiceException {
        try {
            return successJson(query.meta());
        } catch (Exception e) {
            return errorJson("graphQueryMeta 失败 " + e.getMessage());
        }
    }

    @Override
    public String graphQuerySchema(HttpContext context, String graph) throws ServiceException {
        try {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("graphs", system.listGraphs());
            String g = QueryParser.first(graph, system.getConfig().getDefaultGraph());
            out.put("graph", g);
            try {
                out.putAll(system.listLabels(g));
            } catch (Exception e) {
                out.put("error", e.getMessage());
            }
            return successJson(out);
        } catch (Exception e) {
            return errorJson("graphQuerySchema 失败 " + e.getMessage());
        }
    }
}
