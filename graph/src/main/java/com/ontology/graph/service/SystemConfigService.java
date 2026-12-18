package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ontology.graph.config.TuGraphProperties;
import com.ontology.graph.model.entity.TgConnectionConfig;
import com.ontology.graph.storage.JsonFileStore;

import jakarta.annotation.PostConstruct;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SystemConfigService {
    private static final String FILE = "tugraph-config.json";
    private final JsonFileStore store;
    private final TuGraphClient client;

    @PostConstruct
    public void init() {
        TgConnectionConfig c = store.read(FILE, new TypeReference<>() {}, null);
        if (c != null) client.setDynamicConfig(c);
    }

    public TgConnectionConfig getConfig() {
        var c = new TgConnectionConfig();
        BeanUtils.copyProperties(client.effectiveProps(), c);
        c.setPassword("");
        return c;
    }

    public Map<String, Object> testConnection(TgConnectionConfig c) {
        var props = new TuGraphProperties();
        BeanUtils.copyProperties(c, props);
        props.setEnabled(true);
        if (props.getPassword() == null || props.getPassword().isBlank())
            props.setPassword(client.effectiveProps().getPassword());
        var test = new TuGraphClient(props);
        try {
            return test.testConnection();
        } finally {
            test.close();
        }
    }

    public synchronized Map<String, Object> updateConfig(TgConnectionConfig c) {
        if (c.getPassword() == null || c.getPassword().isBlank())
            c.setPassword(client.effectiveProps().getPassword());
        var status = c.isEnabled() ? testConnection(c) : Map.<String, Object>of("connected", false);
        store.write(FILE, c);
        client.setDynamicConfig(c);
        return status;
    }

    public Map<String, Object> testConnection() {
        return client.testConnection();
    }

    public Map<String, Object> meta() {
        return Map.of(
                "app",
                "DTEOntoGraphService",
                "version",
                "1.0.0",
                "tugraphEnabled",
                client.isEnabled(),
                "tugraphBaseUrl",
                client.effectiveProps().getBaseUrl(),
                "defaultGraph",
                client.effectiveProps().getDefaultGraph(),
                "java",
                System.getProperty("java.version"),
                "os",
                System.getProperty("os.name"));
    }

    public List<Map<String, Object>> listGraphs() {
        if (!client.isEnabled()) return List.of();
        try {
            return client.listGraphs();
        } catch (Exception e) {
            return List.of(
                    Map.of(
                            "name",
                            client.effectiveProps().getDefaultGraph(),
                            "configuration",
                            "fallback to default graph"));
        }
    }

    public Map<String, Object> listLabels(String graph) {
        return Map.of(
                "vertexLabels",
                client.listVertexLabels(graph),
                "edgeLabels",
                client.listEdgeLabels(graph));
    }
}
