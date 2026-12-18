package com.example.ontologyaction.action.service;

import com.example.ontologyaction.action.entity.*;
import com.example.ontologyaction.action.repository.*;
import com.example.ontologyaction.common.api.*;
import com.example.ontologyaction.common.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.*;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ValidationService {
    private final JsonSchemaFactory factory =
            JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7);
    private final SchemaValidatorsConfig config =
            SchemaValidatorsConfig.builder().formatAssertionsEnabled(true).typeLoose(false).build();

    public Map<String, Object> validate(ActionDefinition def, Map<String, Object> params) {
        var safeParams = params == null ? Collections.<String, Object>emptyMap() : params;
        JsonNode schema = def.getInputSchema();
        if (schema == null || schema.isNull() || schema.isMissingNode()) return safeParams;
        try {
            var errors = factory.getSchema(schema, config).validate(JsonUtils.toNode(safeParams));
            if (!errors.isEmpty())
                throw new BizException(
                        ResultCode.PARAM_VALIDATION_FAILED,
                        errors.stream()
                                .map(ValidationMessage::getMessage)
                                .collect(Collectors.joining("; ")));
            return safeParams;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ResultCode.PARAM_VALIDATION_FAILED, e.getMessage());
        }
    }

    public void validateSchemaText(String schemaText) {
        if (schemaText == null || schemaText.isBlank()) return;
        try {
            factory.getSchema(JsonUtils.mapper().readTree(schemaText), config);
        } catch (Exception e) {
            throw new BizException(
                    ResultCode.VALIDATION_ERROR, "JSON Schema 不合法 " + e.getMessage());
        }
    }
}
