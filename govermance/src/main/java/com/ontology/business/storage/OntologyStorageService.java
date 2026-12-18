package com.ontology.business.storage;

import com.ontology.bean.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import java.util.stream.Collectors;
import tools.jackson.databind.cfg.DateTimeFeature;
import java.time.LocalDateTime;
import java.util.zip.*;
import java.io.*;
import java.util.function.*;

@Service
@SuppressWarnings({"unchecked","rawtypes"})
public class OntologyStorageService {
    @Autowired private OpenSearchStorageService os;
    public static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS).build();
    private static final String IDX_ONTOLOGY = "ontology";
    private static final String IDX_OBJECT = "ontology_object";
    private static final String IDX_RELATION = "ontology_relation";
    private static final String IDX_METRIC = "ontology_metric";
    private static final String IDX_ACTION = "ontology_action";
    private static final String IDX_RUNBOOK = "ontology_runbook";
    private static final List<String> CHILDREN = List.of(IDX_OBJECT,IDX_RELATION,IDX_METRIC,IDX_ACTION,IDX_RUNBOOK);
    private static final List<String> SEARCH = List.of("name","displayName","description");

    private static Object normalize(Object input) {
        if (input instanceof List<?> list) return list.stream().map(OntologyStorageService::normalize).toList();
        if (!(input instanceof Map<?,?> src)) return input;
        Map<String,Object> out = new LinkedHashMap<>();
        src.forEach((k,v) -> {
            String key = k.toString();
            Object value = v;
            if ("tags".equals(key)) {
                Map<String,String> tags = new LinkedHashMap<>();
                if (v instanceof List<?> tagsList) tagsList.forEach(t -> tags.put(String.valueOf(t),"NA"));
                if (v instanceof Map<?,?> m) m.forEach((a,b) -> tags.put(a.toString(),
                        b==null || b.toString().isBlank() ? "NA" : b.toString()));
                value = v==null ? null : tags;
            } else if (!Set.of("properties","inputSchema","output_schema","fields_mapping","direction_label",
                    "type_params","parameters","headers","range_constraint").contains(key)) value=normalize(v);
            out.put(key,value);
            out.putIfAbsent(key.replaceAll("([a-z])([A-Z])","$1_$2").toLowerCase(Locale.ROOT),value);
            if (key.equals("displayNameCn")) out.put("displayName_CN",value);
            if (key.equals("descriptionCn")) out.put("description_CN",value);
            if (key.equals("display_name")) out.put("displayName",value);
        });
        return out;
    }

    public static <T> T toEntity(Object input, Class<T> type) {
        if (input==null) return null;
        T value = JSON.convertValue(normalize(input),type);
        if (input instanceof Map<?,?> m && m.get("ontologyId") instanceof String id)
            setParent(value,id);
        return value;
    }

    private static void setParent(Object o,String id) {
        if (o instanceof OntologyObject item) item.setOntologyId(id);
        if (o instanceof Relation item) item.setOntologyId(id);
        if (o instanceof Metric item) item.setOntologyId(id);
        if (o instanceof Action item) item.setOntologyId(id);
        if (o instanceof Runbook item) item.setOntologyId(id);
    }

    public static Map<String,Object> toMap(Object o) {
        Map<String,Object> data = JSON.convertValue(o, Map.class);
        if (o instanceof OntologyObject item) data.put("ontologyId",item.getOntologyId());
        if (o instanceof Relation item) data.put("ontologyId",item.getOntologyId());
        if (o instanceof Metric item) data.put("ontologyId",item.getOntologyId());
        if (o instanceof Action item) data.put("ontologyId",item.getOntologyId());
        if (o instanceof Runbook item) data.put("ontologyId",item.getOntologyId());
        return data;
    }

    private String genId() {
        return UUID.randomUUID().toString().replace("-","").substring(0,12);
    }

    private String compositeId(String ontologyId,String id) {
        return ontologyId==null ? id : ontologyId+"_"+id;
    }

    private <T extends CommonMeta> T findByOriginalId(String index,String id,Class<T> type) {
        if (id==null) return null;
        var data = os.get(index,id);
        if (data==null || data.isEmpty()) {
            var found = os.search(index,Map.of("bool",Map.of("must",List.of(Map.of("term",Map.of("id",id))),
                    "must_not",Map.of("exists",Map.of("field","deletedAt")))),0,1);
            if (found.isEmpty()) return null;
            data=found.get(0);
        }
        return data.get("deletedAt")==null ? toEntity(data,type) : null;
    }

    private <T extends CommonMeta> T save(String index,String parent,T item,T old) {
        if (old==null) {
            if (item.getId()==null || item.getId().isBlank()) item.setId(genId());
            item.setCreatedAt(LocalDateTime.now());
        } else {
            item.setId(old.getId());
            item.setCreatedAt(old.getCreatedAt());
            item.setDeletedAt(old.getDeletedAt());
        }
        item.setUpdatedAt(LocalDateTime.now());
        setParent(item,parent);
        if (item.getTags()!=null) {
            item.setTags(new LinkedHashMap<>(item.getTags()));
            item.getTags().replaceAll((k,v) -> v==null || v.isBlank() ? "NA" : v);
        }
        if (!os.save(index,compositeId(parent,item.getId()),toMap(item)))
            throw new IllegalStateException("保存失败 "+item.getName());
        return item;
    }

    private <T> List<T> page(String index,String parent,String q,int page,int size,Class<T> type) {
        return os.search(index,os.buildSearchQuery(parent,q,SEARCH),(page-1)*size,size)
                .stream().map(m -> toEntity(m,type)).toList();
    }

    private static boolean matches(CommonMeta o,String key) {
        return key!=null && (key.equals(o.getName()) || key.equals(o.getDisplayName()) || key.equals(o.getId()));
    }

    public Ontology createOntology(Ontology o) {
        if (o.getStatus()==null) o.setStatus("Draft");
        return save(IDX_ONTOLOGY,null,o,null);
    }

    public Ontology getOntology(String id) {
        return findByOriginalId(IDX_ONTOLOGY,id,Ontology.class);
    }

    public Ontology findOntologyByName(String name) {
        return listOntologies(null,null,null,1,10000).stream().filter(o -> matches(o,name)).findFirst().orElse(null);
    }

    public List<Ontology> listOntologies(String q,String launchStage,String owner,int page,int pageSize) {
        return page(IDX_ONTOLOGY,null,q,page,pageSize,Ontology.class);
    }

    public long countOntologies(String q,String launchStage,String owner) {
        return os.count(IDX_ONTOLOGY,os.buildSearchQuery(null,q,SEARCH));
    }

    public Ontology updateOntology(String id,Ontology o) {
        Ontology old=getOntology(id);
        return old==null ? null : save(IDX_ONTOLOGY,null,o,old);
    }

    public void deleteOntology(String id,boolean hard) {
        for (String index: CHILDREN) {
            for (var child: os.findAll(index,id)) {
                String key=compositeId(id,(String)child.get("id"));
                if (hard) os.delete(index,key);
                else {
                    child.put("deletedAt",LocalDateTime.now().toString());
                    os.save(index,key,child);
                }
            }
        }
        if (hard) os.delete(IDX_ONTOLOGY,id);
        else {
            Ontology o=getOntology(id);
            if (o!=null) {
                o.setDeletedAt(LocalDateTime.now());
                os.save(IDX_ONTOLOGY,id,toMap(o));
            }
        }
    }

    public Ontology publishOntology(String id,String targetStage,String version,String releaseNotes) {
        Ontology o=getOntology(id);
        if (o==null) return null;
        o.setStatus(targetStage);
        return updateOntology(id,o);
    }

    public Ontology cloneOntology(String id,String newName,String version) {
        var root=buildFullData(id);
        root.put("name",newName);
        return getOntology((String)importOntologyJson(JSON.writeValueAsBytes(root)).get("ontologyId"));
    }

    public OntologyObject createObject(String ontologyId,OntologyObject item) {
        if (item.getVisibility()==null) item.setVisibility("PUBLIC");
        if (item.getStatus()==null) item.setStatus("Draft");
        item.setOntology(ontologyId);
        return save(IDX_OBJECT,ontologyId,item,null);
    }

    public OntologyObject getObject(String id) {
        return findByOriginalId(IDX_OBJECT,id,OntologyObject.class);
    }

    public OntologyObject getObjectByName(String ontologyId,String name) {
        return listObjects(ontologyId,null,1,10000).stream().filter(o -> matches(o,name)).findFirst().orElse(null);
    }

    public List<OntologyObject> listObjects(String ontologyId,String q,int page,int pageSize) {
        return page(IDX_OBJECT,ontologyId,q,page,pageSize,OntologyObject.class);
    }

    public long countObjects(String ontologyId,String q) {
        return os.count(IDX_OBJECT,os.buildSearchQuery(ontologyId,q,SEARCH));
    }

    public OntologyObject updateObject(String id,OntologyObject item) {
        OntologyObject old=getObject(id);
        return old==null ? null : save(IDX_OBJECT,old.getOntologyId(),item,old);
    }

    public void deleteObject(String id) {
        OntologyObject old=getObject(id);
        if (old!=null) os.delete(IDX_OBJECT,compositeId(old.getOntologyId(),old.getId()));
    }

    public Relation createRelation(String ontologyId,Relation item) {
        if (item.getJoinType()==null) item.setJoinType("INNER");
        if (item.getIsActive()==null) item.setIsActive(true);
        return save(IDX_RELATION,ontologyId,item,null);
    }

    public Relation getRelation(String id) {
        return findByOriginalId(IDX_RELATION,id,Relation.class);
    }

    public Relation getRelationByName(String ontologyId,String name) {
        return listRelations(ontologyId,null,null,null,1,10000).stream().filter(o -> matches(o,name)).findFirst().orElse(null);
    }

    public List<Relation> listRelations(String ontologyId,String q,String from,String to,int page,int pageSize) {
        if (from!=null || to!=null) return filteredRelations(ontologyId,q,from,to).stream()
                .skip((long)(page-1)*pageSize).limit(pageSize).toList();
        return page(IDX_RELATION,ontologyId,q,page,pageSize,Relation.class);
    }

    public long countRelations(String ontologyId,String q,String from,String to) {
        if (from!=null || to!=null) return filteredRelations(ontologyId,q,from,to).size();
        return os.count(IDX_RELATION,os.buildSearchQuery(ontologyId,q,SEARCH));
    }

    public Relation updateRelation(String id,Relation item) {
        Relation old=getRelation(id);
        return old==null ? null : save(IDX_RELATION,old.getOntologyId(),item,old);
    }

    public void deleteRelation(String id) {
        Relation old=getRelation(id);
        if (old!=null) os.delete(IDX_RELATION,compositeId(old.getOntologyId(),old.getId()));
    }

    public Metric createMetric(String ontologyId,Metric item) {

        return save(IDX_METRIC,ontologyId,item,null);
    }

    public Metric getMetric(String id) {
        return findByOriginalId(IDX_METRIC,id,Metric.class);
    }

    public Metric getMetricByName(String ontologyId,String name) {
        return listMetrics(ontologyId,null,1,10000).stream().filter(o -> matches(o,name)).findFirst().orElse(null);
    }

    public List<Metric> listMetrics(String ontologyId,String q,int page,int pageSize) {
        return page(IDX_METRIC,ontologyId,q,page,pageSize,Metric.class);
    }

    public long countMetrics(String ontologyId,String q) {
        return os.count(IDX_METRIC,os.buildSearchQuery(ontologyId,q,SEARCH));
    }

    public Metric updateMetric(String id,Metric item) {
        Metric old=getMetric(id);
        return old==null ? null : save(IDX_METRIC,old.getOntologyId(),item,old);
    }

    public void deleteMetric(String id) {
        Metric old=getMetric(id);
        if (old!=null) os.delete(IDX_METRIC,compositeId(old.getOntologyId(),old.getId()));
    }

    public Action createAction(String ontologyId,Action item) {
        if (item.getStatus()==null) item.setStatus("ENABLED");
        if (item.getTimeoutMs()==null) item.setTimeoutMs(30000);
        if (item.getIdempotent()==null) item.setIdempotent(false);
        return save(IDX_ACTION,ontologyId,item,null);
    }

    public Action getAction(String id) {
        return findByOriginalId(IDX_ACTION,id,Action.class);
    }

    public Action getActionByName(String name,String ontologyId) {
        return listActions(ontologyId,null,1,10000).stream().filter(o -> matches(o,name)).findFirst().orElse(null);
    }

    public List<Action> listActions(String ontologyId,String q,int page,int pageSize) {
        return page(IDX_ACTION,ontologyId,q,page,pageSize,Action.class);
    }

    public long countActions(String ontologyId,String q) {
        return os.count(IDX_ACTION,os.buildSearchQuery(ontologyId,q,SEARCH));
    }

    public Action updateAction(String id,Action item) {
        Action old=getAction(id);
        return old==null ? null : save(IDX_ACTION,old.getOntologyId(),item,old);
    }

    public void deleteAction(String id) {
        Action old=getAction(id);
        if (old!=null) os.delete(IDX_ACTION,compositeId(old.getOntologyId(),old.getId()));
    }

    public Runbook createRunbook(String ontologyId,Runbook item) {

        return save(IDX_RUNBOOK,ontologyId,item,null);
    }

    public Runbook getRunbook(String id) {
        return findByOriginalId(IDX_RUNBOOK,id,Runbook.class);
    }

    public Runbook getRunbookByName(String ontologyId,String name) {
        return listRunbooks(ontologyId,null,1,10000).stream().filter(o -> matches(o,name)).findFirst().orElse(null);
    }

    public List<Runbook> listRunbooks(String ontologyId,String q,int page,int pageSize) {
        return page(IDX_RUNBOOK,ontologyId,q,page,pageSize,Runbook.class);
    }

    public long countRunbooks(String ontologyId,String q) {
        return os.count(IDX_RUNBOOK,os.buildSearchQuery(ontologyId,q,SEARCH));
    }

    public Runbook updateRunbook(String id,Runbook item) {
        Runbook old=getRunbook(id);
        return old==null ? null : save(IDX_RUNBOOK,old.getOntologyId(),item,old);
    }

    public void deleteRunbook(String id) {
        Runbook old=getRunbook(id);
        if (old!=null) os.delete(IDX_RUNBOOK,compositeId(old.getOntologyId(),old.getId()));
    }

    private List<Relation> filteredRelations(String id,String q,String from,String to) {
        Graph g = new Graph(id);
        return listRelations(id,q,null,null,1,10000).stream().filter(r -> {
            boolean a=from==null || g.id(from).equals(g.id(r.getFrom()));
            boolean b=to==null || g.id(to).equals(g.id(r.getTo()));
            return Objects.equals(from,to) ? a || b : a && b;
        }).toList();
    }

    public List<Field> getObjectFields(String id) {
        var obj=getObject(id);
        return obj==null || obj.getFields()==null ? List.of() : obj.getFields();
    }

    public List<Field> addFields(String id,List<Field> fields) {
        var obj=getObject(id);
        if (obj==null) return List.of();
        if (obj.getFields()==null) obj.setFields(new ArrayList<>());
        obj.getFields().addAll(fields);
        return updateObject(id,obj).getFields();
    }

    public List<Step> getRunbookSteps(String id) {
        var r=getRunbook(id);
        return r==null || r.getSteps()==null ? List.of() : r.getSteps();
    }

    public Step addRunbookStep(String id,Step step) {
        var r=getRunbook(id);
        if (r==null) return null;
        if (r.getSteps()==null) r.setSteps(new ArrayList<>());
        if (step.getOrder()==null) step.setOrder(r.getSteps().size()+1);
        if (step.getOnFailure()==null) step.setOnFailure("ABORT");
        if (step.getIsAutomated()==null) step.setIsAutomated(false);
        r.getSteps().add(step);
        updateRunbook(id,r);
        return step;
    }

    public List<Metric> listMetricsByNames(String id,List<String> names) {
        return listMetrics(id,null,1,10000).stream().filter(m -> names.contains(m.getName())
                || names.contains(m.getDisplayName())).toList();
    }

    public List<Action> listActionsForService(String id,String category,String operation,String targetObject,
                                              String status,int page,int pageSize) {
        return listActions(id,null,1,10000).stream()
                .filter(a -> category==null || category.equals(a.getCategory()))
                .filter(a -> operation==null || operation.equals(a.getOperation()))
                .filter(a -> targetObject==null || targetObject.equals(a.getTargetObject()))
                .filter(a -> status==null || status.equals(a.getStatus()))
                .skip((long)(page-1)*pageSize).limit(pageSize).toList();
    }

    public long countActionsForService(String id,String category,String operation,String targetObject,String status) {
        return listActionsForService(id,category,operation,targetObject,status,1,10000).size();
    }

    public Map<String,Object> executeAction(String id,Map<String,Object> params,boolean dryRun) {
        var a=getAction(id);
        var result=new LinkedHashMap<String,Object>();
        result.put("success",true);
        result.put("jobId",genId());
        result.put("dryRun",dryRun);
        result.put("action",a==null?id:a.getName());
        if (dryRun) result.put("preview",params);
        return result;
    }

    public Map<String,Object> getStats() {
        var result=new LinkedHashMap<String,Object>();
        var all=listOntologies(null,null,null,1,10000);
        result.put("ontologies",all.size());
        for (String index: CHILDREN) result.put(index.substring(9)+"s", all.stream()
                .mapToLong(o -> os.count(index,os.buildOntologyQuery(o.getId()))).sum());
        return result;
    }

    // 图查询共用对象 ID、复合 ID、名称与显示名索引。
    private final class Graph {
        final Map<String,OntologyObject> objects=new LinkedHashMap<>();
        final Map<String,String> aliases=new HashMap<>();
        final List<Relation> relations;
        final Map<String,List<Relation>> adjacent=new HashMap<>();

        Graph(String ontologyId) {
            for (var o:listObjects(ontologyId,null,1,10000)) {
                objects.put(o.getId(),o);
                aliases.put(o.getId(),o.getId());
                aliases.put(compositeId(ontologyId,o.getId()),o.getId());
                if (o.getName()!=null) aliases.put(o.getName(),o.getId());
                if (o.getDisplayName()!=null) aliases.put(o.getDisplayName(),o.getId());
            }
            relations=listRelations(ontologyId,null,null,null,1,10000);
            for (var r:relations) {
                String a=id(r.getFrom()), b=id(r.getTo());
                if (!objects.containsKey(a) || !objects.containsKey(b)) continue;
                adjacent.computeIfAbsent(a,k -> new ArrayList<>()).add(r);
                if (!a.equals(b)) adjacent.computeIfAbsent(b,k -> new ArrayList<>()).add(r);
            }
        }

        String id(String s) { return aliases.getOrDefault(s,s); }

        String next(String v,Relation r,String direction) {
            if (!"backward".equals(direction) && v.equals(id(r.getFrom()))) return id(r.getTo());
            if (!"forward".equals(direction) && v.equals(id(r.getTo()))) return id(r.getFrom());
            return null;
        }

        Map<String,List<String>> bfs(String start,int depth,String direction,String label) {
            Map<String,List<String>> paths=new LinkedHashMap<>();
            if (!objects.containsKey(id(start))) return paths;
            Queue<String> queue=new ArrayDeque<>();
            queue.add(id(start));
            paths.put(id(start),List.of(id(start)));
            while (!queue.isEmpty()) {
                String v=queue.remove();
                if (paths.get(v).size()>depth) continue;
                for (var r:adjacent.getOrDefault(v,List.of())) {
                    if (label!=null && !label.equals(r.getLinkType())) continue;
                    String w=next(v,r,direction);
                    if (w==null || paths.containsKey(w)) continue;
                    List<String> path=new ArrayList<>(paths.get(v));
                    path.add(w);
                    paths.put(w,path);
                    queue.add(w);
                }
            }
            return paths;
        }

        void dfs(String v,String end,int depth,Set<String> seen,List<Relation> path,List<List<Relation>> paths) {
            if (depth<=0 || !seen.add(v)) return;
            for (var r:adjacent.getOrDefault(v,List.of())) {
                if (path.contains(r)) continue;
                String w=next(v,r,"both");
                path.add(r);
                if (end.equals(w)) paths.add(List.copyOf(path));
                else dfs(w,end,depth-1,seen,path,paths);
                path.remove(path.size()-1);
            }
            seen.remove(v);
        }

        List<Relation> edges(Set<String> ids) {
            return relations.stream().filter(r -> ids.contains(id(r.getFrom())) && ids.contains(id(r.getTo()))).toList();
        }
    }

    public Map<String,Object> getRelationGraph(String ontologyId,String object,int depth,String direction) {
        Graph g=new Graph(ontologyId);
        var ids=object==null || object.isBlank() ? g.objects.keySet() : g.bfs(object,depth,direction,null).keySet();
        var edges=g.edges(ids);
        return Map.of("nodes",ids.stream().map(g.objects::get).toList(),"edges",edges,
                "statistics",Map.of("nodeCount",ids.size(),"edgeCount",edges.size()));
    }

    public Map<String,Object> queryDirectRelations(String ontologyId,Map<String,Object> params) {
        return queryFaultSubgraph(ontologyId,"direct-relations",params);
    }

    public Map<String,Object> queryFaultSubgraphExplore(String ontologyId,Map<String,Object> params) {
        return queryFaultSubgraph(ontologyId,"subgraph",params);
    }

    public Map<String,Object> queryPathFind(String ontologyId,Map<String,Object> params) {
        return queryFaultSubgraph(ontologyId,"path-find",params);
    }

    public Map<String,Object> queryNeighbors(String ontologyId,Map<String,Object> params) {
        return queryFaultSubgraph(ontologyId,"neighbors",params);
    }

    public Map<String,Object> queryFaultSubgraph(String ontologyId,String queryType,Map<String,Object> params) {
        Graph g=new Graph(ontologyId);
        String node=(String)params.get("node"), id=g.id(node);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("node",node);
        result.put("nodeId",id);
        switch (queryType) {
            case "direct-relations" -> {
                var edges=g.adjacent.getOrDefault(id,List.of()).stream().filter(r -> params.get("relationType")==null
                        || params.get("relationType").equals(r.getLinkType())).toList();
                var out=edges.stream().filter(r -> id.equals(g.id(r.getFrom()))).toList();
                var in=edges.stream().filter(r -> id.equals(g.id(r.getTo()))).toList();
                result.put("outRelations",out);
                result.put("inRelations",in);
                result.put("total",out.size()+in.size());
            }
            case "subgraph","neighbors" -> {
                int depth=Math.max(1,Math.min(5,Integer.parseInt(params.getOrDefault("depth",
                        queryType.equals("neighbors")?1:2).toString())));
                var paths=g.bfs(node,depth,(String)params.getOrDefault("direction","both"),(String)params.get("labelFilter"));
                result.put("nodes",paths.keySet().stream().map(g.objects::get).toList());
                result.put("edges",g.edges(paths.keySet()));
                result.put("neighbors",paths.keySet().stream().filter(k -> !k.equals(id))
                        .map(k -> Map.of("id",k,"node",g.objects.get(k),"depth",paths.get(k).size()-1)).toList());
            }
            case "path-find" -> {
                String start=g.id((String)params.get("sourceNode")), end=g.id((String)params.get("targetNode"));
                int depth=Math.min(10,Integer.parseInt(params.getOrDefault("maxDepth",5).toString()));
                List<List<Relation>> paths=new ArrayList<>();
                if (start!=null && end!=null) g.dfs(start,end,depth,new HashSet<>(),new ArrayList<>(),paths);
                result.put("sourceId",start);
                result.put("targetId",end);
                result.put("maxDepth",depth);
                result.put("paths",paths.stream().map(p -> Map.of("length",p.size(),"steps",p)).toList());
                result.put("pathCount",paths.size());
            }
            default -> throw new IllegalArgumentException(queryType);
        }
        return result;
    }

    private Set<String> extractObjectReferencesFromExpression(String expr) {
        var names=new LinkedHashSet<String>();
        var matcher=java.util.regex.Pattern.compile("\\b([a-zA-Z_]\\w*)\\.\\w+").matcher(Objects.toString(expr,""));
        while (matcher.find()) names.add(matcher.group(1));
        return names;
    }

    public Map<String,Object> exploreObjectRelations(String ontologyId,String objectName,int depth,String direction) {
        Graph g=new Graph(ontologyId);
        Set<String> ids=new LinkedHashSet<>();
        for (var o:g.objects.values()) {
            if (objectName==null || o.getName().contains(objectName)
                    || Objects.toString(o.getDisplayName(),"").contains(objectName))
                ids.addAll(g.bfs(o.getId(),depth,direction,null).keySet());
        }
        var edges=g.edges(ids);
        return Map.of("nodes",ids.stream().map(g.objects::get).toList(),"edges",edges,
                "statistics",Map.of("nodeCount",ids.size(),"edgeCount",edges.size()));
    }

    public Map<String,Object> getGraphData(String ontologyId,String nodeType,String nodeName,int depth,
                                            String direction,String filterType) {
        Graph g=new Graph(ontologyId);
        var metrics=listMetrics(ontologyId,null,1,10000);
        var actions=listActions(ontologyId,null,1,10000);
        var runbooks=listRunbooks(ontologyId,null,1,10000);
        var ontology=getOntology(ontologyId);
        String root="onto_"+ontologyId;
        Map<String,CommonMeta> nodes=new LinkedHashMap<>();
        nodes.put(root,ontology);
        nodes.putAll(g.objects);
        metrics.forEach(m -> nodes.put(m.getId(),m));
        actions.forEach(a -> nodes.put(a.getId(),a));
        runbooks.forEach(r -> nodes.put(r.getId(),r));
        List<Map<String,String>> edges=new ArrayList<>();
        for (String k:nodes.keySet()) if (!k.equals(root)) edges.add(Map.of("source",root,"target",k,"label","belongs"));
        for (Relation r:g.relations) edges.add(Map.of("source",g.id(r.getFrom()),"target",g.id(r.getTo()),
                "label",Objects.toString(r.getName(),"relation"),"relationId",r.getId()));
        for (Metric m:metrics) for (String ref:extractObjectReferencesFromExpression(m.getExpression()))
            edges.add(Map.of("source",m.getId(),"target",g.id(ref),"label","expression"));
        for (Action a:actions) if (a.getTargetObject()!=null)
            edges.add(Map.of("source",a.getId(),"target",g.id(a.getTargetObject()),"label","targetObject"));
        for (Runbook r:runbooks) {
            if (r.getTargetObject()!=null)
                edges.add(Map.of("source",r.getId(),"target",g.id(r.getTargetObject()),"label","targetObject"));
            if (r.getSteps()!=null) for (Step s:r.getSteps()) for (var e:nodes.entrySet())
                if (matches(e.getValue(),s.getActionRef()) || matches(e.getValue(),s.getMetricRef()))
                    edges.add(Map.of("source",r.getId(),"target",e.getKey(),"label","step"));
        }
        String start=nodes.entrySet().stream().filter(e -> matches(e.getValue(),nodeName)
                && (nodeType==null || nodeType.equalsIgnoreCase(type(e.getValue()))))
                .map(Map.Entry::getKey).findFirst().orElse(root);
        Set<String> seen=new LinkedHashSet<>(List.of(start));
        for (int i=0;i<depth;i++) {
            Set<String> frontier=Set.copyOf(seen);
            for (var e:edges) {
                String a=e.get("source"),b=e.get("target");
                if (!"backward".equals(direction) && frontier.contains(a)) seen.add(b);
                if (!"forward".equals(direction) && frontier.contains(b)) seen.add(a);
            }
        }
        seen.retainAll(nodes.keySet());
        if (filterType!=null && !filterType.isBlank() && !filterType.equals("all"))
            seen.removeIf(k -> !k.equals(start) && !filterType.equalsIgnoreCase(type(nodes.get(k))));
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("ontology",ontology);
        result.put("objects",g.objects.values().stream().filter(o -> seen.contains(o.getId())).toList());
        result.put("relations",g.edges(seen));
        result.put("metrics",metrics.stream().filter(m -> seen.contains(m.getId())).toList());
        result.put("actions",actions.stream().filter(a -> seen.contains(a.getId())).toList());
        result.put("runbooks",runbooks.stream().filter(r -> seen.contains(r.getId())).toList());
        result.put("graphNodes",seen.stream().map(k -> Map.of("id",k,"type",type(nodes.get(k)),"data",nodes.get(k))).toList());
        result.put("graphEdges",edges.stream().filter(e -> seen.contains(e.get("source")) && seen.contains(e.get("target"))).toList());
        result.put("startNodeId",start);
        return result;
    }

    private String type(CommonMeta o) {
        return o instanceof OntologyObject ? "object" : o.getClass().getSimpleName().toLowerCase(Locale.ROOT);
    }

    public Map<String,Object> getSubgraphRelationDetail(String ontologyId,List<String> nodeList) {
        Graph g=new Graph(ontologyId);
        var metrics=listMetrics(ontologyId,null,1,10000);
        Map<String,List<Metric>> related=new LinkedHashMap<>();
        Set<Metric> all=new LinkedHashSet<>();
        for (String key:nodeList) {
            String id=g.id(key);
            var group=metrics.stream().filter(m -> extractObjectReferencesFromExpression(m.getExpression())
                    .stream().anyMatch(s -> id.equals(g.id(s))) || matches(m,key)).toList();
            related.put(id,group);
            all.addAll(group);
        }
        return Map.of("nodeMetrics",related,"metrics",all,"nodeCount",related.size(),"metricCount",all.size());
    }

    public Map<String,Object> querySubgraph(String ontologyId,String start,String end,List<String> objectList,
                                             String keyword,Boolean includeSelfLoop) {
        Graph g=new Graph(ontologyId);
        Set<String> requested=objectList.stream().map(g::id).collect(Collectors.toCollection(LinkedHashSet::new));
        if (!g.objects.keySet().containsAll(requested))
            return Map.of("objects",List.of(),"relations",List.of(),"subgraphs",List.of());
        if (keyword!=null && !keyword.isBlank()) for (var o:g.objects.values())
            if ((o.getName()+" "+o.getDisplayName()+" "+o.getSourceType()).toLowerCase(Locale.ROOT)
                    .contains(keyword.toLowerCase(Locale.ROOT))) requested.add(o.getId());
        if (start!=null && g.objects.containsKey(g.id(start))) requested.add(g.id(start));
        if (end!=null && g.objects.containsKey(g.id(end))) requested.add(g.id(end));
        Set<String> selected=new LinkedHashSet<>(requested);
        List<Object> groups=new ArrayList<>();
        while (!requested.isEmpty()) {
            String seed=requested.contains(g.id(start)) ? g.id(start) : requested.iterator().next();
            var paths=g.bfs(seed,g.objects.size(),"both",null);
            Set<String> component=new LinkedHashSet<>();
            for (var k:requested) if (paths.containsKey(k)) component.addAll(paths.get(k));
            requested.removeAll(component);
            selected.addAll(component);
            var edges=g.edges(component).stream().filter(r -> Boolean.TRUE.equals(includeSelfLoop)
                    || !g.id(r.getFrom()).equals(g.id(r.getTo()))).toList();
            groups.add(Map.of("index",groups.size()+1,"nodeCount",component.size(),"edgeCount",edges.size(),
                    "nodeIds",component,"nodes",component.stream().map(k -> g.objects.get(k).getName()).toList(),
                    "edgeIds",edges.stream().map(Relation::getId).toList(),"edges",edges.stream().map(Relation::getName).toList()));
        }
        var detail=getSubgraphRelationDetail(ontologyId,new ArrayList<>(selected));
        Map<String,Object> nodes=new LinkedHashMap<>(), edges=new LinkedHashMap<>();
        for (String id:selected) {
            var data=toMap(g.objects.get(id));
            data.put("relations",((Map)detail.get("nodeMetrics")).get(id));
            nodes.put(id,data);
        }
        for (Relation r:g.edges(selected)) if (Boolean.TRUE.equals(includeSelfLoop)
                || !g.id(r.getFrom()).equals(g.id(r.getTo()))) edges.put(r.getId(),r);
        return Map.of("nodes",nodes,"edges",edges,"metricRelations",detail.get("nodeMetrics"),
                "metrics",detail.get("metrics"),"subgraphs",groups);
    }

    public Map<String,Object> queryMetricDimension(String ontologyId,String metricName,String question,Integer maxHops) {
        Metric metric=Objects.requireNonNull(getMetricByName(ontologyId,metricName),"指标不存在");
        var refs=extractObjectReferencesFromExpression(metric.getExpression());
        Graph g=new Graph(ontologyId);
        int hops=maxHops==null || maxHops<=0 ? 1 : maxHops;
        List<Object> dimensions=new ArrayList<>();
        for (String ref:refs) for (var entry:g.bfs(ref,hops,"both",null).entrySet()) {
            var o=g.objects.get(entry.getKey());
            List<String> path=entry.getValue().stream().map(k -> g.objects.get(k).getName()).toList();
            List<Field> fields=o.getFields();
            if (fields==null || fields.isEmpty()) {
                Field key=new Field();
                key.setName(o.getPrimaryKey()==null || o.getPrimaryKey().isEmpty()?"id":o.getPrimaryKey().get(0));
                fields=List.of(key);
            }
            for (Field f:fields) {
                var d=toMap(o);
                d.remove("fields");
                d.put("objectId",o.getId());
                d.put("objectName",o.getName());
                d.put("objectDisplayName",o.getDisplayName());
                toMap(f).forEach((k,v) -> d.put("field"+Character.toUpperCase(k.charAt(0))+k.substring(1),v));
                d.put("dimension",String.join(".",path)+"."+f.getName());
                d.put("path",path);
                d.put("hops",path.size()-1);
                d.put("isStart",path.size()==1);
                dimensions.add(d);
            }
        }
        return Map.of("dimensionList",dimensions,"totalCount",dimensions.size(),"maxHops",hops,"referencedObjects",refs);
    }

    private Map<String,Object> cleanSystemFields(Object o) {
        var data=toMap(o);
        data.keySet().removeAll(List.of("id","createdAt","updatedAt","deletedAt","ontology","ontologyId"));
        return data;
    }

    public Map<String,Object> buildFullData(String id) {
        var root=cleanSystemFields(Objects.requireNonNull(getOntology(id),"本体不存在"));
        Map<String,String> names=new HashMap<>();
        for (String index:CHILDREN) {
            List<Map<String,Object>> items=new ArrayList<>();
            for (var row:os.findAll(index,id)) {
                String key=(String)row.get("id");
                names.put(key,(String)row.get("name"));
                names.put(compositeId(id,key),(String)row.get("name"));
                items.add(cleanSystemFields(row));
            }
            root.put(index.substring(9)+"s",items);
        }
        remap(root,names);
        return root;
    }

    private void remap(Object input,Map<String,String> ids) {
        if (input instanceof List<?> list) list.forEach(x -> remap(x,ids));
        if (input instanceof Map<?,?> m) {
            Map<String,Object> data=(Map)m;
            for (String key:List.of("from","to","target_object","targetObject","action_ref","metric_ref","actionRef","metricRef"))
                if (data.get(key) instanceof String v && ids.containsKey(v)) data.put(key,ids.get(v));
            for (String key:List.of("relations","actions","runbooks","steps","automations"))
                if (data.containsKey(key)) remap(data.get(key),ids);
        }
    }

    public byte[] exportOntologyZip(String ontologyId) {
        var root=buildFullData(ontologyId);
        var bytes=new ByteArrayOutputStream();
        try (var zip=new ZipOutputStream(bytes)) {
            for (String key:List.of("objects","relations","metrics","actions","runbooks","ontology")) {
                zip.putNextEntry(new ZipEntry(key+".json"));
                zip.write(JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                        key.equals("ontology") ? root : root.remove(key)));
                zip.closeEntry();
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return bytes.toByteArray();
    }

    public Map<String,Object> importOntologyZip(byte[] data) {
        Map<String,Object> root=new LinkedHashMap<>();
        boolean hasOntology=false;
        try (var zip=new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            int remaining=64*1024*1024;
            while ((entry=zip.getNextEntry())!=null) {
                String name=entry.getName();
                if (!name.matches("(ontology|objects|relations|metrics|actions|runbooks)[.]json")) continue;
                byte[] content=zip.readNBytes(remaining+1);
                remaining-=content.length;
                if (remaining<0) throw new IllegalArgumentException("ZIP 解压后超过 64 MiB");
                if (name.equals("ontology.json")) {
                    root.putAll(JSON.readValue(content,Map.class));
                    hasOntology=true;
                } else root.put(name.substring(0,name.length()-5),JSON.readValue(content,List.class));
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        if (!hasOntology) throw new IllegalArgumentException("缺少 ontology.json");
        return importOntologyJson(JSON.writeValueAsBytes(root));
    }

    public Map<String,Object> importOntologyJson(byte[] jsonData) {
        Map<String,Object> root=JSON.readValue(jsonData,Map.class);
        Map<String,Object> meta=new LinkedHashMap<>(root);
        for (String key:List.of("objects","metrics","relations","actions","runbooks")) meta.remove(key);
        meta.putIfAbsent("name",root.get("model"));
        var ontology=toEntity(meta,Ontology.class);
        if (ontology.getName()==null) throw new IllegalArgumentException("缺少本体名称");
        ontology.setId(null);
        String id=createOntology(ontology).getId();
        Map<String,String> ids=new HashMap<>();
        Map<String,Integer> counts=new LinkedHashMap<>();
        List<String> errors=new ArrayList<>();
        for (String key:List.of("objects","metrics","actions","runbooks","relations")) {
            int count=0;
            if (root.get(key) instanceof List<?> rows) for (Object row:rows) {
                try {
                    Map<String,Object> item=(Map)row;
                    String oldId=(String)item.remove("id");
                    remap(item,ids);
                    CommonMeta created=switch (key) {
                        case "objects" -> createObject(id,toEntity(item,OntologyObject.class));
                        case "metrics" -> createMetric(id,toEntity(item,Metric.class));
                        case "actions" -> createAction(id,convertImportAction(item));
                        case "runbooks" -> createRunbook(id,toEntity(item,Runbook.class));
                        default -> createRelation(id,toEntity(item,Relation.class));
                    };
                    if (oldId!=null) ids.put(oldId,created.getId());
                    if (created.getName()!=null) ids.put(created.getName(),created.getId());
                    count++;
                } catch (RuntimeException ex) {
                    errors.add(key+" "+ex.getMessage());
                }
            }
            counts.put(key,count);
        }
        return Map.of("ontologyId",id,"ontologyName",ontology.getName(),"counts",counts,"errors",errors);
    }

    private Action convertImportAction(Map<String,Object> m) {
        Action a=toEntity(m,Action.class);
        if (!m.containsKey("kind") && !m.containsKey("endpoint")) return a;
        String method=Objects.toString(m.get("method"),"POST").toUpperCase(Locale.ROOT);
        if ("RUNBOOK_CALL".equalsIgnoreCase((String)m.get("kind"))) {
            a.setCategory("FUNCTION");
            a.setOperation("FUNCTION");
        } else {
            a.setCategory("INTEGRATION");
            a.setOperation(method.equals("GET")?"READ":"EXTERNAL_CALL");
            ExecutorConfig ex=new ExecutorConfig();
            ex.setType("REMOTE_HTTP");
            ex.setMethod(method);
            ex.setUrl((String)m.get("endpoint"));
            ex.setAsync(false);
            a.setExecutor(ex);
        }
        a.setTargetObject("NetworkElement");
        a.setVersion("1.0.0");
        if (m.get("input_expression") instanceof String s && s.stripLeading().startsWith("{"))
            a.setInputSchema(JSON.readValue(s,Map.class));
        if (m.get("outputs") instanceof List<?> outputs) {
            Map<String,Object> properties=new LinkedHashMap<>();
            for (Object output:outputs) if (output instanceof Map<?,?> field && field.get("name")!=null)
                properties.put(field.get("name").toString(),Map.of("type",Objects.toString(field.get("type"),"string")));
            a.setOutputSchema(Map.of("type","object","properties",properties));
        }
        return a;
    }

    // 录像中的演示数据仅保留部分示例，启动时不写入。
    private void seedDemoData() {
        importOntologyJson("""
            {"name":"生物育种智能决策本体","displayName":"Breeding AI Decision","status":"Experimental",
             "owner":"breeding_team","objects":[{"name":"germplasm","displayName":"种质资源"}]}
            """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        importOntologyJson("""
            {"name":"ops","objects":[{"name":"NetworkElement"},{"name":"alarm_record"}],
             "relations":[{"name":"generates","from":"NetworkElement","to":"alarm_record"}],
             "metrics":[{"name":"alarm_total","expression":"count_distinct(alarm_record.csn)"}],
             "runbooks":[{"name":"root_cause_analysis","target_object":"NetworkElement",
              "steps":[{"order":1,"title":"告警收集"},{"order":2,"title":"根因分析"}]}]}
            """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
