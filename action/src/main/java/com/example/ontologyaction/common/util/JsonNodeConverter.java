package com.example.ontologyaction.common.util;

import com.fasterxml.jackson.databind.JsonNode;

import jakarta.persistence.*;

@Converter
public class JsonNodeConverter implements AttributeConverter<JsonNode, String> {
    @Override
    public String convertToDatabaseColumn(JsonNode value) {
        return value == null ? null : JsonUtils.toJson(value);
    }

    @Override
    public JsonNode convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) return null;
        try {
            return JsonUtils.mapper().readTree(dbData);
        } catch (Exception e) {
            return null;
        }
    }
}
