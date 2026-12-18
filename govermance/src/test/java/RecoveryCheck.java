import com.ontology.business.storage.*;
import com.ontology.common.*;
import com.ontology.impl.*;
import java.util.*;
import static com.ontology.business.storage.OntologyStorageService.JSON;

public class RecoveryCheck {
    // Only implements term filters and deletion checks needed in these examples.
    static class Memory extends OpenSearchStorageService {
        final Map<String,Map<String,Map<String,Object>>> db=new HashMap<>();
        Map<String,Map<String,Object>> index(String name) {
            return db.computeIfAbsent(name,k -> new LinkedHashMap<>());
        }
        public boolean save(String name,String id,Map<String,Object> data) {
            index(name).put(id,data);
            return true;
        }
        public Map<String,Object> get(String name,String id) { return index(name).get(id); }
        public boolean delete(String name,String id) { return index(name).remove(id)!=null; }
        public List<Map<String,Object>> search(String name,Map<String,Object> query,int from,int size) {
            var must=(List<?>)((Map<?,?>)query.get("bool")).get("must");
            return index(name).values().stream().filter(row -> row.get("deletedAt")==null)
                .filter(row -> must.stream().allMatch(m -> row.entrySet().containsAll(
                        ((Map<?,?>)((Map<?,?>)m).get("term")).entrySet())))
                .skip(from).limit(size).toList();
        }
        public long count(String name,Map<String,Object> query) {
            return search(name,query,0,10000).size();
        }
    }

    static void inject(Object obj,String name,Object value) throws Exception {
        var f=obj.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(obj,value);
    }

    public static void main(String[] args) throws Exception {
        var dbt=new DbtModelMappingService();
        var sample=dbt.convertSample();
        assert ((List<?>)sample.get("metrics")).size()==2;
        assert sample.get("sql_files").toString().contains("fact_alarm_record");
        assert sample.get("semantic_models").toString().contains("count_distinct");
        assert PageResult.of(List.of(),1,20,41).getPagination().getTotalPages()==3;
        System.out.println("dbt and pagination passed");
        var storage=new OntologyStorageService();
        inject(storage,"os",new Memory());
        inject(dbt,"storageService",storage);
        var root=storage.importOntologyJson("""
            {"name":"test","objects":[
             {"name":"server","displayName":"服务器","primaryKey":["id"],"fields":[{"name":"id","dataType":"int"}]},
             {"name":"alarm","fields":[{"name":"server_id"}]}],
             "relations":[{"name":"reports","from":"server","to":"alarm"}],
             "metrics":[{"name":"total","expression":"count(alarm.server_id)"}],
             "actions":[{"name":"check","targetObject":"server"}],
             "runbooks":[{"name":"ops","steps":[{"action_ref":"check","metric_ref":"total"}]}]}
            """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assert root.get("errors").equals(List.of()):root;
        String id=(String)root.get("ontologyId");
        var server=storage.getObjectByName(id,"服务器");
        assert server.getOntologyId().equals(id);
        assert server.getFields().get(0).getDataType().equals("int");
        assert storage.queryPathFind(id,Map.of("sourceNode","server","targetNode","alarm")).get("pathCount").equals(1);
        assert storage.queryMetricDimension(id,"total",null,1).get("totalCount").equals(2);
        assert ((Map<?,?>)storage.querySubgraph(id,null,null,List.of("server","alarm"),null,false).get("edges")).size()==1;
        assert ((List<?>)storage.getGraphData(id,"ontology",null,1,"both",null).get("graphNodes")).size()==6;
        assert ((List<?>)dbt.convertOntologyToDbt(id).get("metrics")).size()==1;
        System.out.println("JSON, graph and metric queries passed");
        var copy=storage.importOntologyZip(storage.exportOntologyZip(id));
        assert copy.get("errors").equals(List.of()):copy;
        String cid=(String)copy.get("ontologyId");
        var newServer=storage.getObjectByName(cid,"server");
        assert !newServer.getId().equals(server.getId());
        assert storage.getRelationByName(cid,"reports").getFrom().equals(newServer.getId());
        var step=storage.getRunbookByName(cid,"ops").getSteps().get(0);
        assert step.getActionRef().equals(storage.getActionByName("check",cid).getId());
        assert step.getMetricRef().equals(storage.getMetricByName(cid,"total").getId());
        storage.deleteOntology(id,false);
        assert storage.getOntology(id)==null && storage.getObject(server.getId())==null;
        var delegate=new OntologyObjectServiceDelegateImpl();
        inject(delegate,"storage",storage);
        var response=JSON.readTree(delegate.listObjects(null,"{\"ontologyName\":\"test\"}"));
        assert response.at("/data/items").size()==2:response;
        storage.deleteOntology(cid,true);
        assert storage.countOntologies(null,null,null)==0;
        System.out.println("ZIP reference remapping, delegate and cascade deletion passed");
    }
}
