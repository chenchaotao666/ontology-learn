package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OntologyImport {
    private String importName;
    private String versionConstraint;
    private String alias;
}
