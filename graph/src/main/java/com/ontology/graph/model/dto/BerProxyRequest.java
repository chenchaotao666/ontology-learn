package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class BerProxyRequest {
    private String path;
    private String method = "POST";
    private Object body;
    private String xxForwardSite;
    private Map<String, String> headers = new LinkedHashMap<>();
}
