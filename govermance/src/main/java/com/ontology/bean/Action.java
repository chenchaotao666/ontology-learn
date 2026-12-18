package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.ALWAYS)
public class Action extends CommonMeta {
    @JsonIgnore
    private String ontologyId;
    private String category;
    private String targetObject;
    private String operation;
    private String version;
    private Map<String, Object> inputSchema;
    @JsonProperty("output_schema")
    private Map<String, Object> outputSchema;
    @JsonProperty("precondition")
    private ActionPrecondition precondition;
    private ExecutorConfig executor;
    private String sideEffects;
    private ApprovalPolicy approvalPolicy;
    private Integer timeoutMs;
    private RetryPolicy retryPolicy;
    private Boolean idempotent;
    @JsonProperty("ai_context")
    private AIContext aiContext;
}
