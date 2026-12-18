package com.ontology.graph.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Getter
@Setter
public class BerProperties {
    @Value("${ontology.graph.ber.qe-base-url:}")
    private String qeBaseUrl = "";

    @Value("${ontology.graph.ber.local-forward:true}")
    private String localForward = "true";

    @Value("${ontology.graph.ber.forward-site:}")
    private String forwardSite = "";

    @Value("${ontology.graph.ber.connect-timeout-ms:8000}")
    private long connectTimeoutMs = 8000;

    @Value("${ontology.graph.ber.read-timeout-ms:15000}")
    private long readTimeoutMs = 15000;

    private volatile String dynamicForwardSite, dynamicQeBaseUrl;

    public String getForwardSite() {
        return dynamicForwardSite == null ? forwardSite : dynamicForwardSite;
    }

    public String getQeBaseUrl() {
        return dynamicQeBaseUrl == null ? qeBaseUrl : dynamicQeBaseUrl;
    }

    public void updateDynamicConfig(String site, String url) {
        if (site != null && !site.isBlank()) dynamicForwardSite = site.trim();
        if (url != null && !url.isBlank()) dynamicQeBaseUrl = url.trim();
    }
}
