package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ontology.graph.config.BerProperties;
import com.ontology.graph.config.RouterProperties;
import com.ontology.graph.query.QueryParser;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BerClient {
    private final TuGraphClient client;
    private final RouterProperties props;
    private final BerProperties berProps;
    private final ObjectMapper mapper;

    public List<Map<String, Object>> executeCypher(String graph, String cypher) {
        if (!props.getTugraphBaseUrl().isBlank())
            throw new IllegalStateException("TuGraph BER 接口尚未接入");
        return client.executeCypher(graph, cypher, null).maps();
    }

    public Map<String, Object> execute(
            String path, String method, Object body, String site, Map<String, String> headers) {
        String base = berProps.getQeBaseUrl();
        if (base.isBlank())
            return Map.of("status", 0, "warning", "未配置 ontology.graph.ber.qe-base-url");
        try {
            var uri = URI.create(base.replaceAll("/+$", "") + "/" + path.replaceFirst("^/+", ""));
            var builder =
                    HttpRequest.newBuilder(uri)
                            .timeout(Duration.ofMillis(berProps.getReadTimeoutMs()))
                            .header("Content-Type", "application/json")
                            .header("xx-local-forward", berProps.getLocalForward());
            String forward = QueryParser.first(site, berProps.getForwardSite());
            if (forward != null) builder.header("xx-forward-site", forward);
            if (headers != null)
                headers.forEach(
                        (k, v) -> {
                            if (!Set.of("xx-forward-site", "xx-local-forward", "content-type")
                                    .contains(k.toLowerCase(Locale.ROOT))) builder.header(k, v);
                        });
            builder.method(
                    QueryParser.first(method, "POST").toUpperCase(Locale.ROOT),
                    body == null
                            ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofByteArray(
                                    mapper.writeValueAsBytes(body)));
            var http =
                    HttpClient.newBuilder()
                            .connectTimeout(Duration.ofMillis(berProps.getConnectTimeoutMs()))
                            .build();
            var response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return Map.of("status", response.statusCode(), "body", response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<Map<String, Object>> executeSql(String sql, String site) {
        var response =
                execute(
                        "/rest/uni/v1/queryengine/commands/executesql",
                        "POST",
                        Map.of("sql", sql),
                        site,
                        null);
        if (!Integer.valueOf(200).equals(response.get("status")))
            throw new IllegalStateException(response.toString());
        try {
            var root = mapper.readTree(response.get("body").toString());
            if (!"0".equals(root.path("retCode").asText()))
                throw new IllegalStateException(root.path("retInfo").asText());
            return mapper.convertValue(root.path("data").path("results"), new TypeReference<>() {});
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
