package com.dteontometadataservice.ontology.constants;

import lombok.Getter;

@Getter
public enum OntologyErrorCode {
    OPENSEARCH_ERROR("dte.ontology.opensearch.error"),
    OPENSEARCH_INDEX_ERROR("dte.ontology.opensearch.index_error"),
    OPENSEARCH_QUERY_ERROR("dte.ontology.opensearch.query_error"),
    OPENSEARCH_BULK_ERROR("dte.ontology.opensearch.bulk_error"),
    MAPPING_RESOURCE_ERROR("dte.ontology.mapping_resource.error"),
    MODEL_TYPE_ERROR("dte.ontology.model_type.error");

    private final String id;

    OntologyErrorCode(String id) {
        this.id = id;
    }
}
