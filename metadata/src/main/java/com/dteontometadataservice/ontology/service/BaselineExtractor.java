package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Service;
import static com.dteontometadataservice.ontology.service.NameNormalizer.*;
import com.dteontometadataservice.ontology.service.InsertParser.TableSamples;

/** 01:10–01:20。按画面重建，评分、过滤和告警文案为近似实现。 */

@Service
public class BaselineExtractor {
    private final DdlParser ddlParser;
    private final InsertParser insertParser;
    private final Optimizer optimizer;

    public BaselineExtractor(DdlParser ddlParser, InsertParser insertParser, Optimizer optimizer) {
        this.ddlParser = ddlParser;
        this.insertParser = insertParser;
        this.optimizer = optimizer;
    }

    public OntologyResult extract(String name, String ddl) {
        return extract(name, ddl, "DDL", true);
    }

    public OntologyResult extract(String name, String content, String type) {
        return extract(name, content, type, true);
    }

    public OntologyResult extract(String name, String content, String type, boolean optimize) {
        return extract(name, content, type, optimize, null, null);
    }

    public OntologyResult extract(String name, String content, String inputType, boolean optimize,
                                  String sourceOverride, String sourceFile) {
        String type = inputType == null ? "AUTO" : inputType.trim().toUpperCase();
        if (content == null) content = "";
        if (sourceOverride == null || sourceOverride.isBlank()) {
            Matcher m = Pattern.compile("(?im)^\\s*(?:#|--|//)?\\s*source\\s*:\\s*([\\w.\\-]+)\\s*$").matcher(content);
            sourceOverride = m.find() ? m.group(1) : null;
        }
        List<RawTable> tables = type.equals("DATA") ? new ArrayList<>() : ddlParser.parse(content);
        Map<String, TableSamples> samples = type.equals("DDL") ? new LinkedHashMap<>() : insertParser.parse(content);
        OntologyResult result = new OntologyResult();
        result.ontology = new OntologyMeta(name == null || name.isBlank() ? "default_ontology" : name.trim());
        QualityReport report = result.qualityReport = new QualityReport();
        report.inputType = samples.isEmpty() ? "DDL" : tables.isEmpty() ? "DATA" : "MIXED";
        if (tables.isEmpty() && !samples.isEmpty()) {
            for (TableSamples ts : samples.values()) {
                RawTable t = new RawTable();
                t.rawTableName = ts.table;
                for (String col : ts.columnOrder) if (!col.startsWith("__pos_")) t.columns.add(new RawColumn(col));
                tables.add(t);
            }
            report.objectWarnings.add("输入仅含数据脚本，字段类型标记为 UNKNOWN，建议补充 DDL");
        }
        report.rawTableCount = tables.size();
        List<RawTable> kept = new ArrayList<>();
        Map<String, ObjectModel> rawToObj = new LinkedHashMap<>();
        Set<String> used = new HashSet<>();
        for (RawTable t : tables) {
            String raw = t.rawTableName;
            String reason = filterReason(t);
            if (reason != null) {
                report.excludedTables.add(Map.of("table", t.schema == null || t.schema.isEmpty() ? raw : t.schema + "." + raw,
                    "reason", reason));
                continue;
            }
            kept.add(t);
            TableSamples ts = samples.get(raw);
            inferPrimaryKey(t, ts);
            ObjectModel o = new ObjectModel();
            String root = normalizeTable(raw);
            o.name = root;
            for (int i = 2; !used.add(o.name); i++) o.name = root + "_" + i;
            o.source = sourceOverride;
            if (sourceFile != null) o.properties.put("source_file", sourceFile);
            o.ontology = result.ontology.name;
            o.primary_key.addAll(t.primaryKeys);
            o.unique_keys.addAll(t.uniqueKeys);
            o.properties.put("raw_table", raw);
            o.properties.put("layer", layerOf(raw));
            o.properties.put("business_root", root);
            if (t.tableComment != null) o.properties.put("raw_comment", t.tableComment);
            if (t.pkInferred) {
                o.confidence = t.pkInferredConfidence;
                o.properties.put("primary_key_source", o.confidence > 0.6 ? "NAME_RULE" : "FALLBACK");
            }
            if (t.bridgeTable) o.properties.put("bridge_table", true);
            if (ts != null) {
                report.sampleTableCount++;
                report.sampleRowCount += ts.rowCount;
                realignPosSamples(t, ts);
            }
            buildFields(t, o, ts);
            if (t.columns.size() <= 3 && t.columns.stream().anyMatch(c -> c.rawColumnName.matches(".*(code|_cd)$"))
                && t.columns.stream().anyMatch(c -> c.rawColumnName.endsWith("name"))) o.source_type = "LOGICAL_ENTITY";
            result.objects.add(o);
            rawToObj.put(raw, o);
            if (o.primary_key.isEmpty()) report.objectWarnings.add("对象 " + o.name + " 缺少主键");
            if (o.fields.isEmpty()) report.objectWarnings.add("对象 " + o.name + " 无挂接业务字段");
        }
        report.excludedTableCount = report.excludedTables.size();
        for (RawTable t : kept) {
            for (RawForeignKey fk : t.foreignKeys) {
                ObjectModel target = rawToObj.get(fk.toTable.substring(fk.toTable.lastIndexOf('.') + 1));
                if (target == null || fk.fromColumns.size() != fk.toColumns.size()) {
                    report.relationWarnings.add("外键端点或列不匹配 " + fk.fromTable + " -> " + fk.toTable);
                    continue;
                }
                RelationModel r = new RelationModel();
                r.from = rawToObj.get(fk.fromTable).name;
                r.to = target.name;
                r.from_columns.addAll(fk.fromColumns);
                r.to_columns.addAll(fk.toColumns);
                StringJoiner cond = new StringJoiner(" AND ");
                for (int i = 0; i < fk.fromColumns.size(); i++)
                    cond.add(fk.fromTable + "." + fk.fromColumns.get(i) + " = " + fk.toTable + "." + fk.toColumns.get(i));
                r.join_condition = cond.toString();
                r.properties.put("from_physical_table", fk.fromTable);
                r.properties.put("to_physical_table", fk.toTable);
                r.properties.put("origin", "PHYSICAL_FOREIGN_KEY");
                result.relations.add(r);
            }
            if (isFact(t.rawTableName) || isEventLog(t.rawTableName)) buildMetrics(t, rawToObj.get(t.rawTableName), result);
        }
        if (optimize) {
            report.phase2Enabled = true;
            optimizer.enrichObjectTypes(kept, result);
            optimizer.enrichFields(kept, result, report, samples);
            optimizer.enrichRelations(kept, result, report);
            optimizer.enrichMetrics(kept, result, report);
            report.stage = "PHASE_2_UNCERTAINTY_OPTIMIZED";
        }
        optimizer.enrichQuality(kept, result, report);
        report.objectCount = result.objects.size();
        report.fieldCount = result.objects.stream().mapToInt(o -> o.fields.size()).sum();
        report.relationCount = result.relations.size();
        report.metricCount = result.metrics.size();
        report.filterRules.addAll(List.of("系统库", "临时表", "备份表"));
        return result;
    }

    private String filterReason(RawTable t) {
        if (Objects.toString(t.schema, "").matches("sys|pg_catalog|information_schema|mysql|performance_schema")) return "系统库";
        if (t.rawTableName.matches("(tmp|temp)_.*|.*_(tmp|temp)")) return "临时表";
        if (t.rawTableName.matches("(bak|backup)_.*|.*_(bak|backup|copy|old)")) return "备份表";
        return null;
    }

    private void inferPrimaryKey(RawTable t, TableSamples ts) {
        if (t.pkDeclared) return;
        int best = -1;
        String key = null;
        int refs = 0;
        for (RawColumn c : t.columns) {
            String n = c.rawColumnName;
            if (n.matches(".*_(id|sk|cd|code)")) refs++;
            if (Objects.toString(c.baseType, "").matches("CLOB|BLOB|JSONB?|BINARY|VARBINARY|XML")) continue;
            Matcher len = Pattern.compile("(?:VAR)?CHAR\\((\\d+)\\)").matcher(Objects.toString(c.rawDataType, ""));
            if (len.find() && Integer.parseInt(len.group(1)) > 250) continue;
            int score = n.equals("id") ? 100 : n.endsWith("_sk") ? 80 : n.endsWith("_id") ? 60
                : n.endsWith("id") ? 50 : n.matches(".*_(key|cd|code)") ? 40 : 0;
            if (c.inlineUnique || t.uniqueKeys.contains(List.of(n))) score += 40;
            if (ts != null && ts.columnValues.containsKey(n) && ts.columnValues.get(n).size() == ts.rowCount) score += 30;
            if (key == null) score += 10;
            if (score > best) {
                best = score;
                key = n;
            }
        }
        t.bridgeTable = refs >= 2 && refs >= t.columns.size() - 1;
        if (key != null) {
            t.primaryKeys.add(key);
            t.pkInferred = true;
            t.pkInferredConfidence = best > 20 ? 0.85 : 0.6;
        }
    }

    private void realignPosSamples(RawTable t, TableSamples ts) {
        for (int i = 0; i < t.columns.size(); i++) {
            String pos = "__pos_" + (i + 1), real = t.columns.get(i).rawColumnName;
            if (ts.columnValues.containsKey(pos)) ts.columnValues.putIfAbsent(real, ts.columnValues.remove(pos));
            if (ts.columnRawValues.containsKey(pos)) ts.columnRawValues.putIfAbsent(real, ts.columnRawValues.remove(pos));
            if (ts.columnSeenCount.containsKey(pos)) ts.columnSeenCount.merge(real, ts.columnSeenCount.remove(pos), Integer::sum);
            if (ts.columnNullCount.containsKey(pos)) ts.columnNullCount.merge(real, ts.columnNullCount.remove(pos), Integer::sum);
        }
    }

    private void buildFields(RawTable t, ObjectModel o, TableSamples ts) {
        Set<String> used = new HashSet<>();
        for (RawColumn c : t.columns) {
            String n = c.rawColumnName;
            FieldModel f = new FieldModel();
            f.name = normalizeColumn(n);
            if (!used.add(f.name)) {
                f.name = n;
                used.add(n);
            }
            f.data_type = mapType(c.baseType);
            f.is_nullable = !c.notNull;
            f.default_value = c.defaultValue;
            f.properties.put("raw_column", n);
            f.properties.put("physical_type", Objects.toString(c.rawDataType, ""));
            if (t.primaryKeys.contains(n)) f.properties.put("is_primary_key", true);
            if (c.comment != null) f.properties.put("raw_comment", c.comment);
            if (ts != null && ts.columnValues.containsKey(n)) {
                Set<String> vals = ts.columnValues.get(n);
                f.properties.put("sample_values", vals.stream().limit(10).toList());
                f.properties.put("sample_distinct_count", vals.size());
                f.properties.put("sample_row_count", ts.rowCount);
            }
            o.fields.add(f);
        }
    }

    private String mapType(String type) {
        if (type == null || type.isBlank()) return "UNKNOWN";
        return switch (type) {
            case "BIGINT" -> "LONG";
            case "INT", "INTEGER", "SMALLINT", "TINYINT", "MEDIUMINT" -> "INTEGER";
            case "DECIMAL", "NUMERIC", "NUMBER", "FLOAT", "DOUBLE", "REAL" -> "DOUBLE";
            case "DATE", "TIME", "TIMESTAMP" -> type;
            case "DATETIME" -> "TIMESTAMP";
            case "BOOL", "BOOLEAN", "BIT" -> "BOOLEAN";
            case "BINARY", "VARBINARY", "BLOB" -> "BINARY";
            default -> "STRING";
        };
    }

    private void buildMetrics(RawTable t, ObjectModel o, OntologyResult result) {
        int before = result.metrics.size();
        for (RawColumn c : t.columns) {
            String n = c.rawColumnName;
            String agg;
            if (t.primaryKeys.contains(n)) agg = "COUNT_DISTINCT";
            else if (!Set.of("INTEGER", "LONG", "DOUBLE").contains(mapType(c.baseType))
                || n.matches(".*_(sk|id|cd|code|type|status|level|no|year|month|day)$")) continue;
            else if (n.matches(".*_(pct|rate|ratio)$")) agg = "AVG";
            else if (n.matches("(.+_)?(cnt|count)(_.+)?")) agg = "COUNT";
            else agg = "SUM";
            MetricModel m = new MetricModel();
            m.name = o.name + "_" + normalizeColumn(n);
            m.expression = agg.equals("COUNT_DISTINCT") ? "COUNT(DISTINCT " + n + ")" : agg + "(" + n + ")";
            m.properties.put("agg", agg);
            m.properties.put("object", o.name);
            m.properties.put("raw_column", n);
            m.properties.put("std_type", mapType(c.baseType));
            result.metrics.add(m);
        }
        if (before == result.metrics.size()) {
            MetricModel m = new MetricModel();
            m.name = o.name + "_row_count";
            m.expression = "COUNT(*)";
            m.properties.put("agg", "COUNT");
            m.properties.put("object", o.name);
            result.metrics.add(m);
        }
    }
}
