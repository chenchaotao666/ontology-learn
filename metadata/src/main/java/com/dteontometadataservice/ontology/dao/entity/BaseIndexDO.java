package com.dteontometadataservice.ontology.dao.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import java.util.UUID;

@Getter
public abstract class BaseIndexDO {
    // 用作 OpenSearch _id，重试时沿用，不写入 _source。
    @JsonIgnore
    public String id = UUID.randomUUID().toString();
}
