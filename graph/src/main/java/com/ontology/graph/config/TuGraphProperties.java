package com.ontology.graph.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter
@Setter
public class TuGraphProperties {
    @Value("${ontology.graph.tugraph.enabled:false}")
    private boolean enabled = false;

    @Value("${ontology.graph.tugraph.base-url:http://127.0.0.1:7070}")
    private String baseUrl = "http://127.0.0.1:7070";

    @Value("${ontology.graph.tugraph.username:admin}")
    private String username = "admin";

    @Value("${ontology.graph.tugraph.password:}")
    private String password = "";

    @Value("${ontology.graph.tugraph.default-graph:default}")
    private String defaultGraph = "default";

    @Value("${ontology.graph.tugraph.connect-timeout-ms:5000}")
    private long connectTimeoutMs = 5000;

    @Value("${ontology.graph.tugraph.read-timeout-ms:15000}")
    private long readTimeoutMs = 15000;
}
