package com.ontology.graph.query;

import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.model.dto.GraphQueryResult;
import com.ontology.graph.model.onto.OntologyInfo;
import com.ontology.graph.service.OntologyModelClient;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class OntologyStorageAdapter implements StorageAdapter {
    private final OntologyModelClient ontologyClient;

    public boolean supports(StorageBackend backend) {
        return backend == StorageBackend.ONTOLOGY_SERVICE;
    }

    public GraphQueryResult execute(GraphQueryRequest req, QueryIR ir, QueryPlan plan) {
        var r = new GraphQueryResult();
        r.setGraph(ir.getGraph());
        r.setQueryType(ir.getType().code());
        r.getWarnings().add("本体模型服务不支持实例查询");
        return r;
    }

    public List<OntologyInfo> listOntologies() {
        return ontologyClient.listOntologies();
    }
}
