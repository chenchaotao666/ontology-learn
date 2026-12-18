package com.dteontometadataservice.ontology.dao;

import java.util.List;

public final class OpenSearchUtils {
    public static final String TYPE_ONTOLOGY = "ontology";
    public static final String TYPE_OBJECT = "object";
    public static final String TYPE_SHARED_PROPERTY = "sharedproperty";
    public static final String TYPE_VALUE_TYPE = "valuetype";
    public static final String TYPE_METRIC = "metric";
    public static final String TYPE_RELATION = "relation";
    public static final List<String> MODEL_TYPES = List.of(
        TYPE_ONTOLOGY, TYPE_OBJECT, TYPE_SHARED_PROPERTY, TYPE_VALUE_TYPE, TYPE_METRIC, TYPE_RELATION);
    public static final String INDEX_PREFIX = "ontology_";
    public static final String ALIAS_SUFFIX = "_active";
    public static final String ACTIVE_ALIAS_PATTERN = "ontology_*_active";
    public static final String MAPPING_RESOURCE_DIR = "opensearch/";
    public static final String MAPPING_RESOURCE_SUFFIX = "_mapping.json";
    public static final String FIELD_NAME = "name";
    public static final int MAX_RESULT_WINDOW = 10000;
    public static final int BULK_MAX_RETRY = 3;
    public static final long BULK_BACKOFF_MS = 1000L;

    private OpenSearchUtils() {}

    public static String buildIndexName(String type, String version) {
        return INDEX_PREFIX + type + "_" + version;
    }

    public static String buildAliasName(String type) {
        return INDEX_PREFIX + type + ALIAS_SUFFIX;
    }

    public static String buildMappingResourcePath(String type) {
        return MAPPING_RESOURCE_DIR + INDEX_PREFIX + type + MAPPING_RESOURCE_SUFFIX;
    }

    public static String parseModelType(String indexName) {
        if (indexName == null || !indexName.startsWith(INDEX_PREFIX)) return null;
        String rest = indexName.substring(INDEX_PREFIX.length());
        int idx = rest.lastIndexOf('_');
        return idx <= 0 ? null : rest.substring(0, idx);
    }
}
