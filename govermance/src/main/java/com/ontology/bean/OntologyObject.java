package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OntologyObject extends CommonMeta {
    @JsonIgnore
    private String ontologyId;
    private String source;
    @JsonProperty("source_type")
    private String sourceType;
    @JsonProperty("primary_key")
    private List<String> primaryKey;
    @JsonProperty("unique_keys")
    private List<List<String>> uniqueKeys;
    private String ontology;
    private String type;
    private String visibility;
    @JsonProperty("ai_context")
    private AIContext aiContext;
    private List<Field> fields;
}
