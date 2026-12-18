package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Service;
import static com.dteontometadataservice.ontology.service.NameNormalizer.*;

/** 01:43–01:56，按画面重建的简化规则。 */

@Service
public class Optimizer {
    private final FieldProfiler fieldProfiler;

    public Optimizer(FieldProfiler fieldProfiler) {
        this.fieldProfiler = fieldProfiler;
    }

    public List<RawTable> mergeTables(List<RawTable> kept, QualityReport report) {
        Map<String, RawTable> groups = new LinkedHashMap<>();
        List<RawTable> merged = new ArrayList<>();
        for (RawTable t : kept) {
            RawTable canon = groups.putIfAbsent(normalizeTable(t.rawTableName), t);
            if (canon == null || canon.primaryKeys.isEmpty()
                    || !new HashSet<>(canon.primaryKeys).equals(new HashSet<>(t.primaryKeys))) merged.add(t);
            else {
                for (RawColumn c : t.columns) if (canon.findColumn(c.rawColumnName) == null) canon.columns.add(c);
                canon.foreignKeys.addAll(t.foreignKeys);
                report.mergedTableCount++;
            }
        }
        return merged;
    }

    public void enrichObjectTypes(List<RawTable> kept, OntologyResult result) {
        for (int i = 0; i < kept.size(); i++) {
            RawTable t = kept.get(i);
            ObjectModel o = result.objects.get(i);
            String n = t.rawTableName;
            o.type = o.source_type.equals("LOGICAL_ENTITY") ? "REFERENCE" : isEventLog(n) ? "EVENT"
                : isFact(n) ? "TRANSACTION" : "ENTITY";
            o.displayName = titleCase(o.name);
            o.description = t.tableComment;
            if (containsCjk(t.tableComment)) o.displayName_CN = o.description_CN = t.tableComment;
            o.tags.add(switch (layerOf(n)) {
                case "dim", "dimension" -> "dimension";
                case "fact", "fct" -> "fact";
                case "stg", "staging" -> "staging";
                case "ods" -> "ods";
                default -> "logical";
            });
            if (o.type.equals("REFERENCE")) o.tags.add("reference");
            o.confidence = 0.7;
        }
    }

    private boolean containsCjk(String s) {
        return s != null && s.matches("(?s).*[一-龥].*");
    }

    public void enrichFields(List<RawTable> kept, OntologyResult result, QualityReport report,
                             Map<String, InsertParser.TableSamples> samples) {
        for (int i = 0; i < kept.size(); i++) {
            RawTable t = kept.get(i);
            for (FieldModel f : result.objects.get(i).fields) {
                String n = (String) f.properties.get("raw_column");
                RawColumn c = t.findColumn(n);
                f.displayName = titleCase(f.name);
                f.description = c.comment;
                if (containsCjk(c.comment)) f.description_CN = f.displayName_CN = c.comment;
                if (!f.is_nullable) f.constraints.add("NOT_NULL");
                if (c.inlineUnique || t.uniqueKeys.contains(List.of(n))) f.constraints.add("UNIQUE");
                boolean numeric = f.data_type.matches("LONG|INTEGER|DOUBLE");
                f.tags.add(n.endsWith("_sk") ? "surrogate_key" : n.matches(".*_(flag|flg)") ? "flag"
                    : n.matches("create_ts|update_ts|.*_by") ? "audit"
                    : numeric && !n.matches(".*_(cd|code|type|status|level)") ? "measure" : "dimension");
                if (n.matches(".*_(calc|computed)")) f.expression = "raw_" + n;
                Matcher pairs = Pattern.compile("(\\w+)\\s*[:：=]").matcher(Objects.toString(c.comment, ""));
                while (pairs.find()) f.enum_values.add(pairs.group(1));
                if (f.enum_values.size() < 2) f.enum_values.clear();
                if (f.properties.get("sample_values") instanceof List<?> vals) {
                    if (f.enum_values.isEmpty() && n.matches(".*_(cd|type|status|flg|flag|level)") && vals.size() <= 12)
                        vals.forEach(v -> f.enum_values.add(v.toString()));
                    if (numeric) for (Object v : vals) {
                        try {
                            double x = Double.parseDouble(v.toString());
                            f.range_constraint.merge("min", x, (a,b) -> Math.min((double)a, (double)b));
                            f.range_constraint.merge("max", x, (a,b) -> Math.max((double)a, (double)b));
                        } catch (NumberFormatException ignored) {}
                    }
                }
                if (!f.enum_values.isEmpty()) {
                    report.enumFieldCount++;
                    f.constraints.add("ENUM");
                }
                f.confidence = f.enum_values.isEmpty() ? 0.75 : 1.0;
                fieldProfiler.profile(f, c, samples.get(t.rawTableName));
            }
        }
    }

    public void enrichRelations(List<RawTable> kept, OntologyResult result, QualityReport report) {
        Set<String> existing = new HashSet<>();
        for (RelationModel r : result.relations)
            for (String col : r.from_columns) existing.add(r.from + "." + col);
        for (int i = 0; i < kept.size(); i++) {
            RawTable t = kept.get(i);
            String from = result.objects.get(i).name;
            for (RawColumn c : t.columns) {
                String col = c.rawColumnName;
                if (existing.contains(from + "." + col) || t.primaryKeys.contains(col) && t.pkDeclared) continue;
                for (int j = 0; j < kept.size(); j++) {
                    RawTable target = kept.get(j);
                    if (target.bridgeTable || target.primaryKeys.size() != 1
                            || !(target.pkDeclared || target.pkInferredConfidence >= 0.85)) continue;
                    String pk = target.primaryKeys.get(0), to = result.objects.get(j).name;
                    boolean self = i == j && col.matches("parent_id|pid|manager_id|reports_to|root_id|parent_sk|superior_id");
                    if (!self && (i == j || !col.matches(".*_(id|sk|cd|code|key)")
                        || !(col.equals(pk) || col.replaceFirst("_[^_]+$", "").equals(to)))) continue;
                    RelationModel r = new RelationModel();
                    r.from = from;
                    r.to = to;
                    r.from_columns.add(col);
                    r.to_columns.add(pk);
                    r.join_condition = t.rawTableName + "." + col + " = " + target.rawTableName + "." + pk;
                    r.properties.put("origin", self ? "IMPLICIT_SELF_REFERENCE" : "IMPLICIT_RULE_NAME_FK");
                    r.join_type = c.notNull ? "INNER" : "LEFT";
                    r.confidence = self ? 0.9 : 0.85;
                    result.relations.add(r);
                    report.implicitRelationCount++;
                    break;
                }
            }
        }
        for (RelationModel r : result.relations) {
            r.link_type = r.from.equals(r.to) ? "instance_of" : "references";
            r.name = r.from + "_" + r.link_type + "_" + r.to;
            r.multiplicity = "N:1";
            if (r.join_type == null) r.join_type = "INNER";
            if (r.confidence == null) r.confidence = 1.0;
            r.directionLabel.put("from_role", r.from);
            r.directionLabel.put("to_role", r.to);
            r.displayName_CN = r.from + " 引用 " + r.to;
        }
    }

    public void enrichMetrics(List<RawTable> kept, OntologyResult result, QualityReport report) {
        for (MetricModel m : result.metrics) {
            String obj = (String) m.properties.get("object");
            for (RelationModel r : result.relations) {
                if (r.from.equals(obj) && !r.to.equals(obj) && !m.dimensions.contains(r.to)) m.dimensions.add(r.to);
            }
            if (!m.dimensions.isEmpty()) report.metricDimensionCount++;
            for (int i = 0; i < kept.size(); i++) {
                if (!result.objects.get(i).name.equals(obj)) continue;
                RawTable t = kept.get(i);
                if (t.columns.stream().anyMatch(c -> c.rawColumnName.matches("is_del_flg|is_deleted|.*_is_del"))) {
                    m.filter = "is_del_flg = 0";
                    report.metricFilterCount++;
                }
                List<String> cols = t.columns.stream().map(c -> c.rawColumnName).toList();
                if (cols.stream().anyMatch(n -> n.matches(".*_(month|ym|yearmonth)"))) m.time_grain = "MONTH";
                else if (cols.stream().anyMatch(n -> n.endsWith("_year"))) m.time_grain = "YEAR";
                else if (cols.stream().anyMatch(n -> n.matches(".*_(date|dt|time|ts)"))) m.time_grain = "DAY";
                RawColumn c = t.findColumn((String)m.properties.get("raw_column"));
                if (c != null) m.displayName_CN = c.comment;
                m.confidence = 0.8;
            }
        }
    }

    public void enrichQuality(List<RawTable> kept, OntologyResult result, QualityReport q) {
        Set<String> used = new HashSet<>(), joined = new HashSet<>();
        Map<String, Set<String>> types = new HashMap<>();
        for (RelationModel r : result.relations) {
            used.add(r.from);
            used.add(r.to);
            for (String c : r.from_columns) joined.add(r.from + "." + c);
            for (String c : r.to_columns) joined.add(r.to + "." + c);
        }
        int fields = 0;
        for (ObjectModel o : result.objects) {
            if (!used.contains(o.name)) q.orphanTables.add(o.name);
            if (o.primary_key.isEmpty()) q.tablesWithoutPk++;
            if (!o.properties.containsKey("raw_comment")) q.tablesWithoutComment++;
            if (!o.properties.containsKey("raw_table")) q.missingTraceCount++;
            for (FieldModel f : o.fields) {
                fields++;
                String n = (String) f.properties.get("raw_column");
                if (n == null) q.missingTraceCount++;
                else {
                    if (!n.matches("[a-z][a-z0-9_]*")) q.lintIssues.add("字段名不符合 snake_case " + n);
                    types.computeIfAbsent(n, k -> new HashSet<>()).add(f.data_type);
                }
                if (!joined.contains(o.name + "." + n)) q.orphanFieldCount++;
                if (f.description == null || f.description.isBlank()) q.fieldsWithoutComment++;
            }
        }
        types.forEach((n, set) -> { if (set.size() > 1) q.lintIssues.add("同名字段类型不一致 " + n + set); });
        q.tableCommentCoverage = kept.isEmpty() ? 0 : 1.0 - (double)q.tablesWithoutComment / kept.size();
        q.fieldCommentCoverage = fields == 0 ? 0 : 1.0 - (double)q.fieldsWithoutComment / fields;
    }
}
