package com.ontology.graph.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.io.File;

@Configuration
public class AppConfig {
    @Value("${ontology.graph.storage-path:./data}")
    private String path = "./data";

    @Value("${ontology.graph.connect-timeout-ms:5000}")
    private int connect = 5000;

    @Value("${ontology.graph.read-timeout-ms:15000}")
    private int read = 15000;

    @Bean
    public com.fasterxml.jackson.databind.ObjectMapper objectMapper() {
        return new com.fasterxml.jackson.databind.ObjectMapper()
                .disable(
                        com.fasterxml.jackson.databind.DeserializationFeature
                                .FAIL_ON_UNKNOWN_PROPERTIES);
    }

    @Bean
    public RestTemplate restTemplate() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connect);
        factory.setReadTimeout(read);
        return new RestTemplate(factory);
    }

    @Bean
    public File dataDir() {
        File dir = new File(path);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IllegalStateException(path);
        return dir;
    }
}
