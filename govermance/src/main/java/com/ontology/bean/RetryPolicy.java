package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class RetryPolicy {
    private Integer maxAttempts;
    private Integer initialBackoffMs;
}
