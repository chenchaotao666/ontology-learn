package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.OntologyGraphServiceDelegate;
import com.ontology.graph.model.entity.OntologyClass;
import com.ontology.graph.service.OntologyService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.Map;

@Lazy
@Component
public class OntologyGraphServiceDelegateImpl implements OntologyGraphServiceDelegate {
    @Autowired private OntologyService ontology;

    @Override
    public String listOntologies(HttpContext context) throws ServiceException {
        try {
            return successJson(ontology.list());
        } catch (Exception e) {
            return errorJson("listOntologies 失败 " + e.getMessage());
        }
    }

    @Override
    public String createOntology(HttpContext context, String body) throws ServiceException {
        try {
            var req = fromJson(body, OntologyClass.class);
            return successJson(ontology.create(req));
        } catch (Exception e) {
            return errorJson("createOntology 失败 " + e.getMessage());
        }
    }

    @Override
    public String ontologySelectors(HttpContext context) throws ServiceException {
        try {
            return successJson(
                    ontology.list().stream()
                            .map(o -> Map.of("id", o.getId(), "name", o.getName()))
                            .toList());
        } catch (Exception e) {
            return errorJson("ontologySelectors 失败 " + e.getMessage());
        }
    }

    @Override
    public String getOntology(HttpContext context, String id) throws ServiceException {
        try {
            return successJson(ontology.get(id));
        } catch (Exception e) {
            return errorJson("getOntology 失败 " + e.getMessage());
        }
    }

    @Override
    public String updateOntology(HttpContext context, String id, String body)
            throws ServiceException {
        try {
            var req = fromJson(body, OntologyClass.class);
            return successJson(ontology.update(id, req));
        } catch (Exception e) {
            return errorJson("updateOntology 失败 " + e.getMessage());
        }
    }

    @Override
    public String deleteOntology(HttpContext context, String id) throws ServiceException {
        try {
            ontology.delete(id);
            return successJson(null, "已删除");
        } catch (Exception e) {
            return errorJson("deleteOntology 失败 " + e.getMessage());
        }
    }
}
