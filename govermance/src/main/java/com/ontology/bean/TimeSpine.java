package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TimeSpine {
    private String tableName;
    private String primaryKey;
    private String timestampColumn;
    private List<String> supportedGrains;
}
