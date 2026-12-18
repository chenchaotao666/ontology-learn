package com.ontology.graph.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter
@Setter
public class OntologyDemoProperties {
    @Value("${ontology.graph.ontology-demo.base-url:}")
    private String baseUrl = "";

    @Value("${ontology.graph.ontology-demo.api-prefix:/api/v1}")
    private String apiPrefix = "/api/v1";

    @Value("${ontology.graph.ontology-demo.page-size:100}")
    private int pageSize = 100;

    @Value("${ontology.graph.ontology-demo.cache-ttl-ms:120000}")
    private long cacheTtlMs = 120000;
}
