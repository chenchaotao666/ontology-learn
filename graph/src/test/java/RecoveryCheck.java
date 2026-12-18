import com.ontology.graph.config.RouterProperties;
import com.ontology.graph.config.TuGraphProperties;
import com.ontology.graph.expression.FieldExpressionEvaluator;
import com.ontology.graph.impl.GraphDelegateHelper;
import com.ontology.graph.impl.GraphQueryServiceDelegateImpl;
import com.ontology.graph.model.dto.GraphQueryRequest;
import com.ontology.graph.model.dto.MappingTestRequest;
import com.ontology.graph.model.dto.ObjectQueryBatchRequest;
import com.ontology.graph.model.dto.ObjectQueryRequest;
import com.ontology.graph.model.dto.RenderQueryRequest;
import com.ontology.graph.model.entity.OntologyClass;
import com.ontology.graph.model.entity.OntologyProperty;
import com.ontology.graph.model.onto.OntologyObject;
import com.ontology.graph.model.onto.OntologyRelation;
import com.ontology.graph.query.QueryParser;
import com.ontology.graph.query.QueryPlanner;
import com.ontology.graph.query.QueryService;
import com.ontology.graph.query.SubgraphExecutor;
import com.ontology.graph.query.TuGraphStorageAdapter;
import com.ontology.graph.service.DataMappingService;
import com.ontology.graph.service.ExpressionEvaluator;
import com.ontology.graph.service.ObjectMappingService;
import com.ontology.graph.service.ObjectQueryService;
import com.ontology.graph.service.OntologyModelClient;
import com.ontology.graph.service.OntologyService;
import com.ontology.graph.service.QueryHistoryService;
import com.ontology.graph.service.Render2TgService;
import com.ontology.graph.service.TgCypherGenerator;
import com.ontology.graph.service.TuGraphClient;
import com.ontology.graph.storage.TtlCache;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.nio.file.*;
import java.util.List;
import java.util.Map;

public class RecoveryCheck {
    private static class MemoryClient extends TuGraphClient {
        MemoryClient() {
            super(new TuGraphProperties());
        }

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public CypherResult executeCypher(String graph, String script, Map<String, Object> params) {
            var r = new CypherResult();
            Object a =
                    Map.of("identity", 1, "label", "Alert", "properties", Map.of("alert_id", "X"));
            Object b =
                    Map.of(
                            "identity",
                            2,
                            "label",
                            "Service",
                            "properties",
                            Map.of("service_id", "Y"));
            Object e =
                    Map.of(
                            "identity",
                            9,
                            "label",
                            "affects",
                            "src",
                            1,
                            "dst",
                            2,
                            "properties",
                            Map.of("count", 3));
            if (script.contains("RETURN p")) {
                r.rows.add(List.of(List.of(a, e, b)));
                r.rows.add(List.of(List.of(a, e, b)));
            } else if (script.contains("RETURN e,m")) r.rows.add(List.of(e, b));
            else r.rows.add(List.of(a));
            return r;
        }
    }

    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("graph-test-");
        System.setProperty("ontology.graph.storage-path", temp.toString());
        try (var context = new AnnotationConfigApplicationContext("com.ontology.graph")) {
            var row = Map.<String, Object>of("n", 7, "s", " abc ");
            assert FieldExpressionEvaluator.evaluate(
                            "CASE WHEN n > 2 THEN UPPER(TRIM(s)) ELSE 'bad' END", row)
                    .equals("ABC");
            assert FieldExpressionEvaluator.evaluate("ROUND((n+1)*2/3,2)", row)
                    .toString()
                    .equals("5.33");
            assert FieldExpressionEvaluator.evaluate(
                            "EXTRACT(YEAR FROM DATE_ADD('2023-12-31', INTERVAL 1 DAY))", row)
                    .equals(2024);
            assert FieldExpressionEvaluator.evaluate(
                            "PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY n)", row)
                    .equals(7);
            var evaluator = context.getBean(ExpressionEvaluator.class);
            assert evaluator.evaluate("coalesce(missing, n)", row).equals(7);
            assert evaluator
                    .evaluate("user.name", Map.of("user", Map.of("name", "张三")))
                    .equals("张三");
            assert context.getBean(RouterProperties.class).isApiSqlObject("BeTunnel1");
            var o = context.getBean(OntologyService.class);
            var c = new OntologyClass();
            c.setName("person");
            c.setTgLabel("Person");
            var prop = new OntologyProperty();
            prop.setName("age");
            prop.setDataType("INT");
            prop.setExpression("n + 1");
            prop.setRequired(true);
            c.getProperties().add(prop);
            o.create(c);
            assert o.get(c.getId()).getProperties().size() == 1;
            c.setDescription("updated");
            o.update(c.getId(), c);
            assert o.get(c.getId()).getDescription().equals("updated");
            var test = new MappingTestRequest();
            test.setOntologyClassId(c.getId());
            test.setSourceData(row);
            var mapped = context.getBean(DataMappingService.class).map(test);
            assert mapped.isValid()
                    && mapped.getMappedProperties().get("age").equals(8)
                    && mapped.getExecutionResult() == null;
            o.delete(c.getId());
            assert o.list().size() == 3 && o.getById(c.getId()) == null;
            test.setOntologyClassId("seed-worksat");
            test.setSourceData(Map.of("personId", "Alice", "companyId", "ACME", "sinceYear", 2018));
            var edge = context.getBean(DataMappingService.class).map(test);
            assert edge.isValid()
                    && edge.getCypher().contains("works_at")
                    && edge.getCypherParameters().get("a").equals("Alice");
            var model =
                    OntologyObject.from(
                            Map.of(
                                    "isStart",
                                    true,
                                    "source_type",
                                    "view",
                                    "primary_key",
                                    List.of("pk"),
                                    "extensions",
                                    Map.of("tugraph_graph", "ops", "tugraph_label", "Service")));
            assert model.isStart()
                    && model.getPrimaryKey().equals("pk")
                    && model.getGraph().equals("ops")
                    && model.getTugraphLabel().equals("Service");
            var render = new RenderQueryRequest();
            var spec = new RenderQueryRequest.RenderNodeSpec();
            spec.setLabel("Alert");
            spec.getFilters().put("name", "O'Brien");
            render.setStartNode(spec);
            var exp = new RenderQueryRequest.RenderExpansionSpec();
            exp.setDirection("IN");
            exp.setMaxDepth(2);
            render.getExpansions().add(exp);
            var preview = context.getBean(Render2TgService.class).query(render);
            assert !preview.isExecuted()
                    && !preview.getGeneratedCypher().contains("O'Brien")
                    && preview.getGeneratedCypher().contains("<-[r*1..2]");
            exp.setMaxDepth(11);
            try {
                context.getBean(TgCypherGenerator.class).translate(render);
                throw new AssertionError();
            } catch (IllegalArgumentException expected) {
            }
            var req = new GraphQueryRequest();
            req.setQueryType("subgraph");
            req.setObjectName("ops_alert");
            req.setInstanceKey("X");
            req.setDepth(99);
            req.setLimit(999);
            var parser = context.getBean(QueryParser.class);
            var ir = parser.parse(req);
            assert ir.getDepth() == 5 && ir.getLimit() == 500;
            var service = context.getBean(QueryService.class);
            var result = service.execute(req);
            assert !result.isExecuted() && result.getGeneratedCypher().contains("Alert");
            var history = context.getBean(QueryHistoryService.class);
            assert history.listAll().size() == 2;
            history.clear();
            assert history.listAll().isEmpty();
            var api = context.getBean(GraphQueryServiceDelegateImpl.class);
            assert Boolean.TRUE.equals(
                    GraphDelegateHelper.jsonToMap(api.graphNeighbors(null, "{\"nodeId\":\"1\"}"))
                            .get("success"));
            assert Boolean.FALSE.equals(
                    GraphDelegateHelper.jsonToMap(api.graphPath(null, "{}")).get("success"));
            var client = new MemoryClient();
            var mappings = context.getBean(ObjectMappingService.class);
            var executor =
                    new SubgraphExecutor(
                            context.getBean(OntologyModelClient.class), mappings, client);
            var adapter = new TuGraphStorageAdapter(client, mappings, executor);
            req.setQueryType("PATH");
            req.setSourceNodeId("1");
            req.setTargetNodeId("2");
            req.setIncludeEdgeProps(false);
            ir = parser.parse(req);
            result = adapter.execute(req, ir, new QueryPlanner().plan(ir));
            assert result.isExecuted()
                    && result.getNodes().size() == 2
                    && result.getEdges().size() == 1
                    && result.getPaths().get(0).getLength() == 1
                    && result.getEdges().get(0).getProperties().isEmpty();
            var q = new ObjectQueryRequest();
            q.setObjectName("ops_alert");
            q.setInstanceKey("X");
            var relation =
                    OntologyRelation.from(
                            Map.of("from", "ops_alert", "to", "ops_service", "name", "affects"));
            var sub =
                    executor.executeWithSkeleton(
                            q, mappings.findOntologyByObject("ops_alert"), List.of(relation));
            assert sub.getNodes().size() == 2 && sub.getRelations().size() > 0;
            var batch = new ObjectQueryBatchRequest();
            batch.setObjectNames(List.of("ops_alert"));
            batch.setInstanceKeys(List.of("X", "X", "Y"));
            assert context.getBean(ObjectQueryService.class).batchQuery(batch).getTotalKeys() == 2;
            var cache = new TtlCache<String, Integer>(50000);
            assert cache.getOrLoad("key", () -> 1) == 1 && cache.getOrLoad("key", () -> 2) == 1;
            cache.clear();
            assert cache.getOrLoad("key", () -> 2) == 2;
            System.out.println(
                    "Passed Spring wiring, expressions, CRUD, mapping, preview, history, delegates,"
                            + " graph traversal, batch and cache checks");
        } finally {
            try (var files = Files.list(temp)) {
                for (var f : files.toList()) Files.delete(f);
            }
            Files.delete(temp);
        }
    }
}
