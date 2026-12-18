package com.ontology.business.storage;

import com.ontology.bean.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.*;

import java.util.regex.Pattern;

@Service
public class DbtModelMappingService {
    @Autowired private OntologyStorageService storageService;

    public Map<String,Object> convertOntologyToDbt(String ontologyId) {
        return convertObjectsToDbt(ontologyId, null);
    }

    public Map<String,Object> convertObjectsToDbt(String ontologyId, List<String> objectNames) {
        Ontology ontology = Objects.requireNonNull(storageService.getOntology(ontologyId), "本体不存在");
        List<OntologyObject> all = storageService.listObjects(ontologyId, null, 1, 10000);
        List<OntologyObject> selected = all.stream().filter(o -> objectNames == null || objectNames.isEmpty()
                || objectNames.contains(o.getName()) || objectNames.contains(o.getDisplayName())).toList();
        return doConvert(ontology, selected, all, storageService.listMetrics(ontologyId, null, 1, 10000),
                storageService.listRelations(ontologyId, null, null, null, 1, 10000));
    }

    public Map<String,Object> convertFromInput(Map<String,Object> inputJson) {
        Ontology o = OntologyStorageService.toEntity(inputJson.getOrDefault("ontology", Map.of()), Ontology.class);
        if (o.getName() == null) o.setName("custom_ontology");
        if (o.getDisplayName() == null) o.setDisplayName("自定义本体");
        List<OntologyObject> objects = parse(inputJson.get("objects"), OntologyObject.class);
        return doConvert(o, objects, objects, parse(inputJson.get("metrics"), Metric.class), List.of());
    }

    private <T> List<T> parse(Object input, Class<T> type) {
        if (!(input instanceof List<?> items)) return List.of();
        return items.stream().map(x -> OntologyStorageService.toEntity(x, type)).toList();
    }

    public Map<String,Object> convertSample() {
        return convertFromInput(OntologyStorageService.JSON.readValue("""
            {
              "ontology":{"name":"asset_monitor","displayName":"资产监控本体"},
              "objects":[
                {"name":"physical_server","displayName":"物理服务器","source":"dim_physical_server",
                 "primary_key":["server_id"],"fields":[
                  {"name":"server_id","displayName":"服务器ID","data_type":"string","is_nullable":false},
                  {"name":"server_name","displayName":"服务器名称","data_type":"string"},
                  {"name":"room_id","displayName":"机房ID","data_type":"string"},
                  {"name":"status","displayName":"状态","data_type":"string",
                   "properties":{"enum_values":["online","offline","fault"],
                                 "aliases":{"online":"在线","offline":"离线","fault":"故障"}}}]},
                {"name":"alarm_record","displayName":"告警记录","source":"fact_alarm_record",
                 "primary_key":["csn"],"fields":[
                  {"name":"csn","displayName":"告警流水号","data_type":"string"},
                  {"name":"server_id","displayName":"服务器ID","data_type":"string"},
                  {"name":"alarm_level","displayName":"告警级别","data_type":"string",
                   "enum_values":["critical","warning","info"]},
                  {"name":"cleared","displayName":"是否清除","data_type":"int","properties":{"enum_values":[0,1]}},
                  {"name":"occur_time","displayName":"发生时间","data_type":"timestamp",
                   "properties":{"time_granularity":"minute"}}]}],
              "metrics":[
                {"name":"alarm_total","displayName":"告警总数","type":"MEASURE",
                 "expression":"count_distinct(alarm_record.csn)","time_grain":"occur_time"},
                {"name":"active_alarm_total","displayName":"活动告警总数","type":"MEASURE",
                 "expression":"count_distinct(case when alarm_record.cleared = 0 then alarm_record.csn end)",
                 "time_grain":"occur_time"}]
            }
            """, new tools.jackson.core.type.TypeReference<Map<String,Object>>() {}));
    }

    private static Map<String,Object> map(Object... values) {
        Map<String,Object> result = new LinkedHashMap<>();
        for (int i=0; i<values.length; i+=2)
            if (values[i+1]!=null) result.put((String)values[i], values[i+1]);
        return result;
    }

    private static List<Field> fields(OntologyObject o) {
        return o.getFields()==null ? List.of() : o.getFields();
    }

    private List<String> primaryKey(OntologyObject o) {
        if (o.getPrimaryKey()!=null && !o.getPrimaryKey().isEmpty()) return o.getPrimaryKey();
        List<String> names = fields(o).stream().map(Field::getName).toList();
        if (names.isEmpty()) return List.of();
        return List.of(names.contains("id") ? "id" : names.stream()
                .filter(n -> n.endsWith("_id")).findFirst().orElse(names.get(0)));
    }

    private String dataType(Field f) {
        String type = Objects.toString(f.getDataType(), "").toLowerCase(Locale.ROOT);
        if (type.matches(".*(time|date).*")) return "timestamp";
        if (type.matches(".*(int|long|short).*")) return "int";
        if (type.matches(".*(double|float|decimal|number).*")) return "float";
        return type.startsWith("bool") ? "boolean" : "string";
    }

    private Map<String,Object> doConvert(Ontology ontology, List<OntologyObject> objects,
            List<OntologyObject> all, List<Metric> metrics, List<Relation> relations) {
        List<Object> physical = new ArrayList<>(), sqlFiles = new ArrayList<>(),
                semantic = new ArrayList<>(), dbtMetrics = new ArrayList<>();
        for (OntologyObject o : objects) {
            String name = o.getName();
            String description = Objects.toString(o.getDescription(), o.getDisplayName());
            List<Object> columns = new ArrayList<>(), entities = new ArrayList<>(),
                    dimensions = new ArrayList<>(), measures = new ArrayList<>();
            List<String> select = new ArrayList<>();
            String time = null;
            for (Field f : fields(o)) {
                String n = f.getName(), expr = Objects.toString(f.getExpression(), n);
                String desc = Objects.toString(f.getDescription(), f.getDisplayName());
                select.add(n.equals(expr) ? n : expr+" AS "+n);
                Map<String,Object> p = f.getProperties()==null ? Map.of() : f.getProperties();
                Object values = p.getOrDefault("enum_values", f.getEnumValues());
                boolean pk = primaryKey(o).contains(n);
                List<Object> tests = new ArrayList<>();
                if (pk || Boolean.FALSE.equals(f.getIsNullable())) tests.add("not_null");
                if (pk) tests.add("unique");
                if (values!=null) tests.add(map("accepted_values",map("values",values)));
                columns.add(map("name",n,"description",desc,"data_type",dataType(f),"tests",tests));
                if (pk) {
                    entities.add(map("name",name+"_"+n,"type","primary","expr",expr));
                    continue;
                }
                for (OntologyObject target : all) {
                    if (target==o) continue;
                    for (String key : primaryKey(target)) {
                        boolean linked = relations.stream().anyMatch(r ->
                            matches(r.getFrom(),o) && matches(r.getTo(),target)
                            && ((r.getFieldsMapping()!=null && key.equals(r.getFieldsMapping().get(n)))
                            || (r.getFromColumns()!=null && r.getFromColumns().contains(n))));
                        if (linked || (n.endsWith("_id") && n.equals(key)) || n.equals(target.getName()+"_id"))
                            entities.add(map("name",target.getName()+"_"+key,"type","foreign","expr",expr));
                    }
                }
                boolean temporal = dataType(f).equals("timestamp");
                if (temporal && time==null) time=n;
                Map<String,Object> meta = map("synonyms_cn",p.get("synonyms_cn"),"synonyms_en",p.get("synonyms_en"),
                        "allowed_values",values,"aliases",p.get("aliases"),"enum_catalog",p.get("enum_catalog"));
                dimensions.add(map("name",n,"description",desc,"expr",expr,"type",temporal?"time":"categorical",
                        "type_params",temporal?map("time_granularity",p.getOrDefault("time_granularity","day")):null,
                        "config",meta.isEmpty()?null:map("meta",meta)));
            }
            if (time==null) {
                time="created_at";
                dimensions.add(map("name",time,"type","time","type_params",map("time_granularity","day")));
            }
            physical.add(map("name",name,"description",description,"config",map("materialized","table"),"columns",columns));
            String sql = "SELECT\n    "+(select.isEmpty()?"*":String.join(",\n    ",select))
                    +"\nFROM\n    {{ ref('"+Objects.toString(o.getSource(),name)+"') }}\n";
            if (o.getProperties()!=null && o.getProperties().get("filter") instanceof String filter && !filter.isBlank())
                sql+="WHERE\n    "+filter+"\n";
            sqlFiles.add(map("file_name",name+".sql","model_name",name,"content",sql));
            for (Metric m : metrics) {
                String expr = Objects.toString(m.getExpression(),"");
                if (!Pattern.compile("\\b"+Pattern.quote(name)+"\\.").matcher(expr).find()) continue;
                var matcher = Pattern.compile("(?is)^\\s*(count_distinct|count|sum|avg|min|max|median)\\s*\\((.*)\\)\\s*$").matcher(expr);
                String agg = "sum";
                if (matcher.matches()) {
                    agg=matcher.group(1).toLowerCase(Locale.ROOT);
                    expr=matcher.group(2).trim();
                }
                String measure = m.getName()+"_measure";
                measures.add(map("name",measure,"agg",agg,"expr",expr.replace(name+".",""),"description",m.getDescription()));
                String type = switch (Objects.toString(m.getType(),"MEASURE")) {
                    case "COUNTER", "CUMULATIVE" -> "cumulative";
                    case "RATIO" -> "ratio";
                    case "DERIVED" -> "derived";
                    default -> "simple";
                };
                dbtMetrics.add(map("name",m.getName(),"label",m.getDisplayName(),"description",m.getDescription(),
                        "type",type,"type_params",map("measure",measure),"filter",m.getFilter()));
            }
            semantic.add(map("name",name+"_semantic","description",description,"model","ref('"+name+"')",
                    "defaults",map("agg_time_dimension",time),"entities",entities,"dimensions",dimensions,"measures",measures));
        }
        return map("ontology",map("name",ontology.getName(),"display_name",ontology.getDisplayName(),
                        "description",ontology.getDescription()),"physical_models",physical,"sql_files",sqlFiles,
                "semantic_models",semantic,"metrics",dbtMetrics,"stats",map("object_count",objects.size(),
                "metric_count",metrics.size(),"physical_model_count",physical.size(),"sql_file_count",sqlFiles.size(),
                "semantic_model_count",semantic.size(),"dbt_metric_count",dbtMetrics.size()));
    }

    private boolean matches(String value, OntologyObject o) {
        return value!=null && (value.equals(o.getName()) || value.equals(o.getId()));
    }
}
