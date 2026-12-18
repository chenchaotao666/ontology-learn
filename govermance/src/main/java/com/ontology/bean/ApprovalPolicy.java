package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.List;

@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ApprovalPolicy {
    private Boolean required;
    private List<String> approvers;
    private String approvalMode;
}
