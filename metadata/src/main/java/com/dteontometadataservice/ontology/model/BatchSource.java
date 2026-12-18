package com.dteontometadataservice.ontology.model;

public class BatchSource {
    public String source;
    public String sourceFile;
    public String taskId;
    public OntologyResult result;
    public String error;

    public BatchSource() {}

    public BatchSource(String source, String sourceFile, OntologyResult result, String error) {
        this.source = source;
        this.sourceFile = sourceFile;
        this.result = result;
        this.error = error;
    }
}
