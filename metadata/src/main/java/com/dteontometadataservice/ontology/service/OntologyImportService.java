package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;
import org.yaml.snakeyaml.*;
import java.nio.charset.StandardCharsets;

@SuppressWarnings("unchecked")

@Service
public class OntologyImportService {
    @Value("${ontology.manager.base-url:http://127.0.0.1:8080}")
    private String baseUrl;
    @Value("${ontology.manager.import-path:/api/v1/ontologies/import-full-yaml}")
    private String importPath;
    private static final List<String> KEYS = List.of("objects","relations","metrics","actions","runbooks");

    private RestClient client() {
        return RestClient.builder().baseUrl(baseUrl)
            .requestFactory(new org.springframework.http.client.SimpleClientHttpRequestFactory()).build();
    }

    public Map<String, Object> importToManager(OntologyResult r) {
        String name = r.ontology.name;
        Map<String, Object> resp = new LinkedHashMap<>();
        try {
            var existing = fetchExistingFull(name);
            var merged = mergeExistingWithNew(existing, r);
            byte[] bytes = buildFullYamlFromMap(merged).getBytes(StandardCharsets.UTF_8);
            var form = new LinkedMultiValueMap<String, Object>();
            form.add("file", new ByteArrayResource(bytes) {
                @Override public String getFilename() { return name + "_full.yaml"; }
            });
            Map<String,Object> body = client().post().uri(importPath).contentType(MediaType.MULTIPART_FORM_DATA)
                .accept(MediaType.APPLICATION_JSON).body(form).retrieve().body(Map.class);
            if (body == null) throw new IllegalStateException("导入响应为空");
            resp.putAll(body);
            for (String key : KEYS) {
                if (body.get(key) instanceof Map<?,?> counts && !counts.containsKey("success")) {
                    int created = counts.get("created") instanceof Number n ? n.intValue() : 0;
                    int updated = counts.get("updated") instanceof Number n ? n.intValue() : 0;
                    ((Map<String,Object>) counts).put("success", created + updated);
                }
            }
            resp.put("success", !resp.containsKey("error"));
            resp.put("mergeMode", existing == null ? "CREATE" : "MERGE");
            for (String k : KEYS.subList(0, 3)) {
                String suffix = Character.toUpperCase(k.charAt(0)) + k.substring(1);
                resp.put("merged" + suffix, ((List<?>) merged.get(k)).size());
                if (existing != null) resp.put("existing" + suffix, ((List<?>) existing.get(k)).size());
            }
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", e.getMessage());
        }
        return resp;
    }

    private Map<String,Object> fetchExistingFull(String name) {
        try {
            String json = client().get().uri("/api/v1/ontologies/{name}/export-full-json", name)
                .accept(MediaType.APPLICATION_JSON).retrieve().body(String.class);
            Map<String,Object> full = JsonMapper.builder().build().readValue(json, Map.class);
            if (!full.containsKey("ontology") && full.get("data") instanceof Map<?,?> data)
                full = (Map<String,Object>) data;
            if (!full.containsKey("ontology")) throw new IllegalArgumentException("本体响应格式异常");
            for (String k : KEYS) {
                full.putIfAbsent(k, new ArrayList<>());
                for (var item : (List<Map<String,Object>>) full.get(k))
                    item.keySet().removeAll(Set.of("id","createdAt","updatedAt","ontology","ontologyId","created_at","updated_at"));
            }
            return full;
        } catch (HttpClientErrorException.NotFound e) {
            // 还原时只将 404 视为新建，其他读取失败时停止全量写入。
            return null;
        }
    }

    private Map<String,Object> mergeExistingWithNew(Map<String,Object> existing, OntologyResult r) {
        Map<String,Object> merged = existing == null ? new LinkedHashMap<>() : new LinkedHashMap<>(existing);
        if (existing == null) {
            Map<String,Object> on = new LinkedHashMap<>();
            put(on, "name", r.ontology.name);
            put(on, "status", "ACTIVE");
            put(on, "owner", r.ontology.owner);
            put(on, "properties", r.ontology.properties);
            merged.put("ontology", on);
            for (String key : KEYS) merged.put(key, new ArrayList<>());
        }
        merge(merged, "objects", r.objects.stream().map(this::mapObject).toList());
        merge(merged, "relations", r.relations.stream().map(this::mapRelation).toList());
        merge(merged, "metrics", r.metrics.stream().map(this::mapMetric).toList());
        return merged;
    }

    private void merge(Map<String,Object> full, String key, List<Map<String,Object>> added) {
        List<Map<String,Object>> items = new ArrayList<>((List<Map<String,Object>>) full.get(key));
        Map<Object,Integer> index = new HashMap<>();
        for (int i = 0; i < items.size(); i++) index.put(items.get(i).get("name"), i);
        for (var item : added) {
            Integer i = index.get(item.get("name"));
            if (i == null) items.add(item);
            else items.set(i, item);
        }
        full.put(key, items);
    }

    public String buildFullYamlFromMap(Map<String,Object> full) {
        DumperOptions opt = new DumperOptions();
        opt.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opt.setIndent(2);
        opt.setPrettyFlow(true);
        return new Yaml(opt).dump(full);
    }

    public String buildFullYaml(OntologyResult r) {
        return buildFullYamlFromMap(mergeExistingWithNew(null, r));
    }

    private Map<String, Object> mapObject(ObjectModel x) {
        Map<String, Object> m = new LinkedHashMap<>();
        put(m, "name", x.name);
        put(m, "displayName", x.displayName);
        put(m, "displayName_CN", x.displayName_CN);
        put(m, "description", x.description);
        put(m, "description_CN", x.description_CN);
        put(m, "status", "ACTIVE");
        put(m, "source", x.source);
        put(m, "source_type", x.source_type);
        put(m, "primary_key", x.primary_key);
        put(m, "unique_keys", x.unique_keys);
        put(m, "type", x.type);
        put(m, "visibility", x.visibility);
        put(m, "tags", tagsMap(x.tags));
        put(m, "properties", x.properties);
        put(m, "fields", x.fields.stream().map(this::mapField).toList());
        return m;
    }

    private Map<String, Object> mapField(FieldModel x) {
        Map<String, Object> m = new LinkedHashMap<>();
        put(m, "name", x.name);
        put(m, "displayName", x.displayName);
        put(m, "displayName_CN", x.displayName_CN);
        put(m, "description", x.description);
        put(m, "description_CN", x.description_CN);
        put(m, "data_type", x.data_type);
        put(m, "expression", x.expression);
        put(m, "is_nullable", x.is_nullable);
        put(m, "default_value", x.default_value);
        put(m, "constraints", x.constraints);
        put(m, "enum_values", x.enum_values);
        put(m, "range_constraint", x.range_constraint);
        put(m, "tags", tagsMap(x.tags));
        put(m, "properties", x.properties);
        return m;
    }

    private Map<String, Object> mapRelation(RelationModel x) {
        Map<String, Object> m = new LinkedHashMap<>();
        put(m, "name", x.name);
        put(m, "displayName_CN", x.displayName_CN);
        put(m, "from", x.from);
        put(m, "to", x.to);
        put(m, "join_condition", x.join_condition);
        put(m, "from_columns", x.from_columns);
        put(m, "to_columns", x.to_columns);
        put(m, "fields_mapping", x.fields_mapping);
        put(m, "link_type", x.link_type);
        put(m, "multiplicity", x.multiplicity);
        put(m, "join_type", x.join_type);
        put(m, "direction_label", x.directionLabel);
        put(m, "is_active", x.is_active);
        put(m, "properties", x.properties);
        return m;
    }

    private Map<String, Object> mapMetric(MetricModel x) {
        Map<String, Object> m = new LinkedHashMap<>();
        put(m, "name", x.name);
        put(m, "displayName_CN", x.displayName_CN);
        put(m, "type", x.type);
        put(m, "expression", x.expression);
        put(m, "filter", x.filter);
        put(m, "time_grain", x.time_grain);
        put(m, "cumulative_window", x.cumulative_window);
        put(m, "grain_to_date", x.grain_to_date);
        put(m, "dimensions", x.dimensions);
        put(m, "properties", x.properties);
        return m;
    }

    private Map<String,String> tagsMap(List<String> tags) {
        Map<String,String> m = new LinkedHashMap<>();
        for (String t : tags) m.put(t, "true");
        return m;
    }

    private void put(Map<String,Object> m, String k, Object v) {
        if (v == null || v instanceof String s && s.isBlank() || v instanceof Collection<?> c && c.isEmpty()
                || v instanceof Map<?,?> map && map.isEmpty()) return;
        m.put(k, v);
    }
}
