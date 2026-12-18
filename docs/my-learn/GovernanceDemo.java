import com.ontology.business.storage.OntologyStorageService;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static com.ontology.business.storage.OntologyStorageService.JSON;

// Run from the repository root after dot-sourcing govermance/verify.ps1.
public class GovernanceDemo {
    public static void main(String[] args) throws Exception {
        var db = new RecoveryCheck.Memory();
        var service = new OntologyStorageService();
        RecoveryCheck.inject(service, "os", db);
        var yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        Map<String,Object> input = yaml.load(Files.readString(Path.of("docs/my-learn/retail.yaml")));
        try {
            System.out.println(service.importOntologyJson(JSON.writeValueAsBytes(input)));
        } catch (IllegalArgumentException e) {
            System.out.println("Original: " + e.getMessage());
        }

        // Adapt only this in-memory copy of the sample.
        var root = new LinkedHashMap<String,Object>();
        ((Map<?,?>)input.remove("ontology")).forEach((key,value) -> root.put(key.toString(),value));
        root.putAll(input);
        var result = service.importOntologyJson(JSON.writeValueAsBytes(root));
        System.out.println(result);
        db.db.forEach((index, docs) -> System.out.println(index + " = " + docs.size()));
        String id = (String)result.get("ontologyId");
        String name = "sales_order_order_amt";
        var metric = service.getMetricByName(id, name);
        System.out.println(metric.getExpression() + " dimensions = " + metric.getDimensions());
        System.out.println("Before: " + service.queryMetricDimension(id,name,null,1).get("totalCount"));
        metric.setExpression("SUM(sales_order.order_amt)");
        service.updateMetric(metric.getId(),metric);
        var dimensions = service.queryMetricDimension(id,name,null,1);
        System.out.println("After: " + dimensions.get("totalCount"));
        for (Object row : (List<?>)dimensions.get("dimensionList")) {
            System.out.println(((Map<?,?>)row).get("dimension"));
        }
        System.out.println("Paths: " + service.queryPathFind(id,
                Map.of("sourceNode","customer","targetNode","product")).get("pathCount"));
    }
}
