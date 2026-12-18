package com.ontology.bean;

import com.fasterxml.jackson.annotation.*;
import lombok.Data;
import java.util.Map;
import java.time.LocalDateTime;

@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class CommonMeta {
    private String id;
    private String name;
    private String displayName;
    @JsonProperty("displayName_CN")
    private String displayNameCn;
    private String description;
    @JsonProperty("description_CN")
    private String descriptionCn;
    private String status;
    private String owner;
    private Map<String, String> tags;
    private Map<String, Object> properties;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}
