package com.example.ontologyaction.remote;

import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

@Component
public class RemoteOntologyClient {
    private final String baseUrl;
    private final HttpClient httpClient =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public RemoteOntologyClient(
            @Value("${ontology.remote.base-url:http://127.0.0.1:8080}") String baseUrl) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public String baseUrl() {
        return baseUrl;
    }

    public List<JsonNode> listOntologies(String keyword) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("page", 1);
        body.put("pageSize", 100);
        if (keyword != null && !keyword.isBlank()) body.put("q", keyword.trim());
        return itemsOf(request("/api/v1/ontologies/list", body));
    }

    public List<JsonNode> listOntologies() {
        return listOntologies(null);
    }

    public JsonNode getOntology(String idOrName) {
        return request("/api/v1/ontologies/" + encode(idOrName), null).path("data");
    }

    public JsonNode findOntologyByName(String name) {
        for (var o : listOntologies()) if (name.equals(o.path("name").asText())) return o;
        return null;
    }

    public List<JsonNode> listOntologyActions(String ontologyId) {
        return itemsOf(
                request(
                        "/api/v1/ontologies/actions/list",
                        Map.of("ontologyName", ontologyId, "page", 1, "pageSize", 100)));
    }

    public JsonNode getAction(String actionIdOrName) {
        return request("/api/v1/ontologies/actions/" + encode(actionIdOrName), null).path("data");
    }

    public JsonNode findActionByKey(String ontologyId, String actionName) {
        return tryGetJsonData(
                "/api/v1/external/actions/by-name/"
                        + encode(actionName)
                        + "?ontologyName="
                        + encode(ontologyId));
    }

    public JsonNode findActionByName(String actionName) {
        return tryGetJsonData("/api/v1/external/actions/by-name/" + encode(actionName));
    }

    private JsonNode tryGetJsonData(String path) {
        try {
            var node = request(path, null).get("data");
            return node == null || node.isNull() ? null : node;
        } catch (BizException e) {
            return null;
        }
    }

    private List<JsonNode> itemsOf(JsonNode root) {
        var items = new ArrayList<JsonNode>();
        root.path("data").path("items").forEach(items::add);
        return items;
    }

    private String encode(String s) {
        return URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }

    private JsonNode request(String path, Map<String, Object> body) {
        try {
            var builder =
                    HttpRequest.newBuilder(URI.create(baseUrl + path))
                            .timeout(Duration.ofSeconds(15));
            if (body != null)
                builder.header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JsonUtils.toJson(body)));
            var response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2)
                throw new BizException(
                        ResultCode.REMOTE_SERVICE_ERROR, "HTTP " + response.statusCode());
            var root = JsonUtils.mapper().readTree(response.body());
            if (root.path("code").asInt(-1) != 200)
                throw new BizException(
                        ResultCode.REMOTE_SERVICE_ERROR, root.path("message").asText());
            return root;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new BizException(ResultCode.REMOTE_SERVICE_ERROR, e.getMessage());
        }
    }
}
