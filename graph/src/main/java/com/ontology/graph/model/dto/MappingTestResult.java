package com.ontology.graph.model.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class MappingTestResult {
    private String ontologyClassName;
    private String tgLabel;
    private String tgType;
    private String cypher;
    private Map<String, Object> mappedProperties = new LinkedHashMap<>();
    private String parameterizedCypher;
    private Map<String, Object> cypherParameters = new LinkedHashMap<>();
    private List<FieldMapping> fieldMappings = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private boolean valid;
    private Object executionResult;
    private String executedGraph;

    @Getter
    @Setter
    public static class FieldMapping {
        private String fieldName;
        private String expression;
        private String tgProperty;
        private String dataType;
        private Object sourceValue;
        private Object mappedValue;
        private boolean mapped;
        private String message;
    }
}
