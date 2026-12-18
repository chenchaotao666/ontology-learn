package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class QualityReport {
    public int rawTableCount;
    public int excludedTableCount;
    public int sampleTableCount;
    public int sampleRowCount;
    public String inputType = "DDL";
    public int objectCount;
    public int fieldCount;
    public int relationCount;
    public int metricCount;
    public List<Map<String, String>> excludedTables = new ArrayList<>();
    public List<String> objectWarnings = new ArrayList<>();
    public List<String> relationWarnings = new ArrayList<>();
    public String stage = "PHASE_1_DETERMINISTIC_BASELINE";
    public String engine = "RULE";
    public boolean phase2Enabled;
    public int mergedTableCount;
    public int implicitRelationCount;
    public int enumFieldCount;
    public int metricFilterCount;
    public int metricDimensionCount;
    public List<String> phase2Notes = new ArrayList<>();
    public List<String> filterRules = new ArrayList<>();
    public List<String> lintIssues = new ArrayList<>();
    public int tablesWithoutComment;
    public int tablesWithoutPk;
    public int fieldsWithoutComment;
    public double tableCommentCoverage;
    public double fieldCommentCoverage;
    public List<String> orphanTables = new ArrayList<>();
    public int orphanFieldCount;
    public int missingTraceCount;
}
