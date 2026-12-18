package com.dteontometadataservice.ontology.model;

public class RawColumn {
    public String rawColumnName;
    public String rawDataType;
    public String baseType;
    public boolean notNull;
    public String defaultValue = "";
    public String comment;
    public boolean inlinePrimaryKey;
    public boolean inlineUnique;
    public String inlineRefTable;
    public String inlineRefColumn;

    public RawColumn(String rawColumnName) {
        this.rawColumnName = rawColumnName;
    }
}
