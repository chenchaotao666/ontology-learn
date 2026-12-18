package com.ontology.graph.model.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TgConnectionConfig {
    private boolean enabled;
    private String baseUrl;
    private String username;
    private String password;
    private String defaultGraph;
    private long connectTimeoutMs;
    private long readTimeoutMs;
}
