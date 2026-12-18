package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class VerifiedQuery {
    private String name;
    private String scenario;
    private String question;
    private LocalDateTime verifiedAt;
    private String verifiedBy;
    private Boolean useAsOnboardingQuestion;
    private String language;
    private String query;
}
