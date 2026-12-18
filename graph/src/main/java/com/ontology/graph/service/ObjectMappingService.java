package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ontology.graph.model.mapping.ObjectMapping;
import com.ontology.graph.model.mapping.ObjectMappingConfig;
import com.ontology.graph.model.mapping.OntologyMapping;
import com.ontology.graph.model.mapping.RelationMapping;
import com.ontology.graph.model.onto.OntologyObject;
import com.ontology.graph.storage.JsonFileStore;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ObjectMappingService {
    private final JsonFileStore store;
    private final OntologyModelClient ontologyClient;
    private final TuGraphClient tuGraphClient;
    private static final String FILE = "object-mapping.json";

    private OntologyMapping sample(String graph, String prefix, String objects, String relations) {
        var om = new OntologyMapping();
        om.setOntologyId(graph);
        om.setOntologyName(graph);
        om.setGraph(graph);
        for (String token : objects.split(" ")) {
            String[] pair = token.split(":");
            var o = new ObjectMapping();
            o.setName(prefix + pair[0].toLowerCase(Locale.ROOT));
            o.setId(o.getName());
            o.setDisplayName(pair[0]);
            o.setTgLabel(pair[0]);
            o.setTgKeyField(pair[1] + "_id");
            o.setGraph(graph);
            o.setCategory("OBJECT");
            om.getObjects().put(o.getName(), o);
        }
        for (String token : relations.split(" ")) {
            String[] pair = token.split(":");
            var r = new RelationMapping();
            r.setName(pair[0]);
            r.setId(pair[0]);
            r.setDisplayName(pair[0]);
            r.setTgEdge(pair[1]);
            r.setDirection("OUT");
            om.getRelations().put(r.getName(), r);
        }
        return om;
    }

    private ObjectMappingConfig defaults() {
        var cfg = new ObjectMappingConfig();
        cfg.getOntologyMappings()
                .add(
                        sample(
                                "intelligent_ops",
                                "ops_",
                                "Alert:alert Incident:incident Service:service Host:host Log:log"
                                        + " Application:app Metric:metric Team:team Runbook:runbook"
                                        + " Action:action",
                                "team_owns_service:owns team_responds_incident:responds"
                                        + " action_executes_incident:executes"
                                        + " runbook_has_step_action:has_step"
                                        + " runbook_resolves_incident:resolves"
                                        + " metric_monitors_service:monitors"
                                        + " service_depends_service:depends_on"));
        cfg.getOntologyMappings()
                .add(
                        sample(
                                "bio_breeding",
                                "breeding_",
                                "Experiment:exp Variety:variety Marker:marker Environment:env"
                                        + " Phenotype:pheno Parent:parent Trait:trait Gene:gene",
                                "experiment_conducted_in_environment:conducted_in"
                                        + " experiment_includes_variety:includes"
                                        + " variety_adapted_environment:adapted_to"
                                        + " variety_expresses_phenotype:expresses"
                                        + " variety_bred_from_parent:bred_from"
                                        + " parent_carries_gene:carries"));
        return cfg;
    }

    public static String resolveTgLabel(OntologyObject o) {
        return o.getTugraphLabel() == null || o.getTugraphLabel().isBlank()
                ? o.getName()
                : o.getTugraphLabel();
    }

    public ObjectMappingConfig getConfig() {
        var cfg = store.read(FILE, new TypeReference<ObjectMappingConfig>() {}, null);
        if (cfg == null) {
            cfg = defaults();
            store.write(FILE, cfg);
        }
        if (ontologyClient.configured())
            try {
                for (var info : ontologyClient.listOntologies()) {
                    var om = new OntologyMapping();
                    om.setOntologyId(info.getId());
                    om.setOntologyName(info.getName());
                    om.setDisplayName(info.display());
                    var objects = ontologyClient.listObjects(info.getId());
                    String graph =
                            objects.stream()
                                    .filter(o -> !"manual".equalsIgnoreCase(o.getSourceType()))
                                    .map(OntologyObject::getSource)
                                    .filter(s -> s != null && !s.isBlank())
                                    .findFirst()
                                    .orElse(tuGraphClient.effectiveProps().getDefaultGraph());
                    om.setGraph(graph);
                    for (var obj : objects) {
                        var o = new ObjectMapping();
                        o.setName(obj.getName());
                        o.setId(obj.getId());
                        o.setDisplayName(obj.display());
                        o.setGraph(Objects.requireNonNullElse(obj.getGraph(), graph));
                        o.setTgLabel(resolveTgLabel(obj));
                        o.setTgKeyField(Objects.requireNonNullElse(obj.getPrimaryKey(), "id"));
                        o.setCategory("OBJECT");
                        for (var f : obj.getFields()) {
                            var fm = new ObjectMapping.FieldMapping();
                            fm.setFieldName(f.getName());
                            fm.setTgProperty(f.getName());
                            fm.setExpression(f.getExpression());
                            fm.setDataType(f.getDataType());
                            o.getFieldMappings().add(fm);
                        }
                        om.getObjects().put(o.getName(), o);
                    }
                    for (var rel : ontologyClient.listRelations(info.getId())) {
                        var r = new RelationMapping();
                        r.setId(rel.getId());
                        r.setName(rel.getName());
                        r.setDisplayName(rel.display());
                        r.setDirection("OUT");
                        r.setTgEdge(
                                rel.getTugraphEdge() == null
                                        ? rel.getName()
                                        : rel.getTugraphEdge());
                        om.getRelations().put(r.getName(), r);
                    }
                    cfg.getOntologyMappings().add(om);
                }
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("加载远程映射失败，使用本地映射", ex);
            }
        return cfg;
    }

    public void reload() {
        ontologyClient.clearCache();
    }

    public OntologyMapping findOntologyByObject(String key) {
        return getConfig().findOntologyByObject(key);
    }

    public ObjectMapping findObject(String key) {
        return getConfig().findObject(key);
    }

    public Map<String, Object> summary() {
        return Map.of("ontologyMappings", getConfig().getOntologyMappings());
    }
}
