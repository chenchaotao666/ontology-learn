package com.ontology.graph.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Component
@Getter
@Setter
public class RouterProperties {
    @Value("${ontology.graph.router.apisql-keywords:betunnel}")
    private String apiSqlKeywordsStr = "betunnel";

    @Value("${ontology.graph.router.python-script-path:}")
    private String pythonScriptPath = "";

    @Value("${ontology.graph.router.python-command:python3}")
    private String pythonCommand = "python3";

    @Value("${ontology.graph.router.python-script-timeout-ms:30000}")
    private long pythonScriptTimeoutMs = 30000;

    @Value("${ontology.graph.router.python-script-enabled:true}")
    private boolean pythonScriptEnabled = true;

    @Value("${ontology.graph.router.qe-base-url:}")
    private String qeBaseUrl = "";

    @Value("${ontology.graph.router.tugraph-base-url:}")
    private String tugraphBaseUrl = "";

    public List<String> getApiSqlKeywords() {
        return Arrays.stream(apiSqlKeywordsStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
    }

    public void setApiSqlKeywords(List<String> list) {
        apiSqlKeywordsStr = String.join(",", list);
    }

    public boolean isApiSqlObject(String name) {
        return name != null
                && getApiSqlKeywords().stream()
                        .anyMatch(
                                k ->
                                        name.toLowerCase(Locale.ROOT)
                                                .contains(k.toLowerCase(Locale.ROOT)));
    }
}
