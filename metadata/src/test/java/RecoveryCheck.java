import com.dteontometadataservice.ontology.service.*;
import java.nio.file.*;
import java.util.List;

// 为本次还原添加。仅做内存提取和 YAML 序列化，不发起 HTTP 请求。
public class RecoveryCheck {
    public static void main(String[] args) throws Exception {
        var parser = new InsertParser();
        var extractor = new BaselineExtractor(new DdlParser(), parser, new Optimizer(new FieldProfiler()));
        var r = extractor.extract("retail", Files.readString(Path.of("sample.sql")), "AUTO");
        var q = r.qualityReport;
        assert q.rawTableCount == 5 && q.excludedTableCount == 1;
        assert q.objectCount == 4 && q.fieldCount == 24 && q.relationCount == 2;
        assert q.sampleTableCount == 3 && q.sampleRowCount == 8;
        assert r.metrics.stream().anyMatch(m -> m.expression.equals("SUM(order_amt)")
            && m.dimensions.equals(List.of("customer", "product")) && "DAY".equals(m.time_grain));
        assert parser.parse("INSERT INTO t VALUES ('a,b',NULL),('x''y',2);")
            .get("t").columnRawValues.get("__pos_1").equals(List.of("a,b", "x'y"));
        assert new SpiderCsvReader().extractDdlStatements("table_name,DDL\nt,\"CREATE TABLE t (\na int,b text)\"")
            .equals(List.of("CREATE TABLE t (\na int,b text)"));
        String yaml = new OntologyImportService().buildFullYaml(r);
        assert yaml.contains("sales_order") && yaml.contains("customer");
        System.out.printf("objects=%d fields=%d relations=%d metrics=%d samples=%d%n",
            q.objectCount, q.fieldCount, q.relationCount, q.metricCount, q.sampleRowCount);
    }
}
