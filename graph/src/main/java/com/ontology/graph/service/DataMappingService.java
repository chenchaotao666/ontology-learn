package com.ontology.graph.service;

import static com.ontology.graph.service.TgCypherGenerator.esc;

import com.ontology.graph.model.dto.MappingTestRequest;
import com.ontology.graph.model.dto.MappingTestResult;
import com.ontology.graph.model.entity.OntologyProperty;
import com.ontology.graph.query.QueryParser;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Objects;
import java.util.StringJoiner;

@Service
@RequiredArgsConstructor
public class DataMappingService {
    private final ExpressionEvaluator evaluator;
    private final OntologyService ontologyService;
    private final TuGraphClient client;

    public MappingTestResult map(MappingTestRequest req) {
        var cls = ontologyService.get(req.getOntologyClassId());
        var r = new MappingTestResult();
        r.setOntologyClassName(cls.getName());
        r.setTgLabel(cls.getTgLabel());
        r.setTgType(cls.getTgType());
        r.setValid(true);
        StringJoiner fields = new StringJoiner(", ", "{", "}");
        var params = r.getCypherParameters();
        for (var p : cls.getProperties()) {
            var f = new MappingTestResult.FieldMapping();
            r.getFieldMappings().add(f);
            f.setFieldName(p.getName());
            f.setExpression(p.getExpression());
            f.setTgProperty(QueryParser.first(p.getTgProperty(), p.getName()));
            f.setDataType(p.getDataType());
            try {
                Object v =
                        evaluator.evaluate(
                                QueryParser.first(p.getExpression(), p.getName()),
                                req.getSourceData());
                f.setSourceValue(v);
                if (v == null) v = p.getDefaultValue();
                if (v == null && (p.isRequired() || p.isPrimaryKey()))
                    throw new IllegalArgumentException("缺少必填值");
                if (v == null) continue;
                Object value = coerce(p.getDataType(), v);
                f.setMappedValue(value);
                f.setMapped(true);
                r.getMappedProperties().put(f.getTgProperty(), value);
                String key = "p" + params.size();
                params.put(key, value);
                fields.add(esc(f.getTgProperty()) + ": $" + key);
            } catch (Exception e) {
                f.setMessage(e.getMessage());
                r.setValid(false);
                r.getWarnings().add(p.getName() + " " + e.getMessage());
            }
        }
        String cypher;
        if ("EDGE".equalsIgnoreCase(cls.getTgType())) {
            String a = endpoint("a", cls.getSourceClassId(), cls.getSourceRefField(), req, r),
                    b = endpoint("b", cls.getTargetClassId(), cls.getTargetRefField(), req, r);
            cypher =
                    "MATCH "
                            + a
                            + ", "
                            + b
                            + " CREATE (a)-[r:"
                            + esc(cls.getTgLabel())
                            + " "
                            + fields
                            + "]->(b) RETURN r";
        } else cypher = "CREATE (n:" + esc(cls.getTgLabel()) + " " + fields + ") RETURN n";
        r.setCypher(cypher);
        r.setParameterizedCypher(cypher);
        if ("EXECUTE".equalsIgnoreCase(req.getMode()) && r.isValid()) {
            String graph =
                    QueryParser.first(req.getGraph(), client.effectiveProps().getDefaultGraph());
            r.setExecutionResult(client.executeCypher(graph, cypher, params));
            r.setExecutedGraph(graph);
        }
        return r;
    }

    private String endpoint(
            String alias, String id, String ref, MappingTestRequest req, MappingTestResult r) {
        var c = ontologyService.get(id);
        String pk =
                c.getProperties().stream()
                        .filter(OntologyProperty::isPrimaryKey)
                        .map(OntologyProperty::getTgProperty)
                        .findFirst()
                        .orElse(ref);
        Object val = req.getSourceData().get(ref);
        if (val == null) {
            r.setValid(false);
            r.getWarnings().add("缺少关联字段 " + ref);
        }
        r.getCypherParameters().put(alias, val);
        return "(" + alias + ":" + esc(c.getTgLabel()) + " {" + esc(pk) + ": $" + alias + "})";
    }

    private Object coerce(String type, Object v) {
        String s = v.toString().trim();
        return switch (Objects.requireNonNullElse(type, "STRING").toUpperCase(Locale.ROOT)) {
            case "INT", "INTEGER" -> v instanceof Number n ? n.intValue() : Integer.valueOf(s);
            case "LONG" -> v instanceof Number n ? n.longValue() : Long.valueOf(s);
            case "DOUBLE", "FLOAT" -> Double.valueOf(s);
            case "BOOLEAN" ->
                    switch (s.toLowerCase(Locale.ROOT)) {
                        case "true", "1" -> true;
                        case "false", "0" -> false;
                        default -> throw new IllegalArgumentException("无法转换为 BOOLEAN " + s);
                    };
            case "OBJECT", "LIST" -> v;
            default -> v.toString();
        };
    }
}
