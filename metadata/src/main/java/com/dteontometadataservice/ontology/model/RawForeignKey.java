package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;

public class RawForeignKey {
    public String fromTable;
    public List<String> fromColumns = new ArrayList<>();
    public String toTable;
    public List<String> toColumns = new ArrayList<>();
}
