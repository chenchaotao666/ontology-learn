package com.dteontometadataservice.ontology.model;

import java.util.ArrayList;
import java.util.List;

public class OntologyResult {
    public OntologyMeta ontology;
    public List<ObjectModel> objects = new ArrayList<>();
    public List<RelationModel> relations = new ArrayList<>();
    public List<MetricModel> metrics = new ArrayList<>();
    public QualityReport qualityReport;
}
