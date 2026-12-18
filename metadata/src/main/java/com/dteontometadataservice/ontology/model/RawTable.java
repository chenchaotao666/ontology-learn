package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;

public class RawTable {
    public String schema;
    public String rawTableName;
    public String tableComment;
    public List<RawColumn> columns = new ArrayList<>();
    public List<String> primaryKeys = new ArrayList<>();
    public List<List<String>> uniqueKeys = new ArrayList<>();
    public List<RawForeignKey> foreignKeys = new ArrayList<>();
    public boolean pkDeclared;
    public boolean pkInferred;
    public double pkInferredConfidence;
    public boolean bridgeTable;

    public RawColumn findColumn(String physicalName) {
        for (RawColumn c : columns) {
            if (c.rawColumnName.equalsIgnoreCase(physicalName)) return c;
        }
        return null;
    }
}
