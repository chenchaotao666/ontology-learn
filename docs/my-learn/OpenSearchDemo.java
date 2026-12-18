import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

public class OpenSearchDemo {
    static final String BASE = System.getenv("OS_URL");
    static final boolean LIVE = BASE != null && !BASE.isBlank();
    static final String INDEX = "learn_orders_" + (LIVE ? UUID.randomUUID() : "demo");
    static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    static void request(String method, String path, String body) throws Exception {
        System.out.println(method + " " + path);
        if (!LIVE) {
            System.out.println(body.strip() + "\n");
            return;
        }
        URI uri = URI.create(BASE.replaceFirst("/+$", "") + path);
        var builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(40));
        String user = System.getenv("OS_USER"), password = System.getenv("OS_PASSWORD");
        if (user != null && !user.isBlank()) {
            if (!"https".equalsIgnoreCase(uri.getScheme()) || password == null)
                throw new IllegalArgumentException("Basic authentication requires HTTPS and OS_PASSWORD");
            String token = Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + token);
        }
        builder.header("Content-Type", "application/json");
        var publisher = body.isBlank() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        var response = CLIENT.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        System.out.println(response.body());
        if (response.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + response.statusCode());
    }

    public static void main(String[] args) throws Exception {
        String index = "/" + INDEX;
        request("PUT", index, """
            {
              "settings": {"number_of_shards": 1, "number_of_replicas": 0},
              "mappings": {"dynamic": "strict", "properties": {
                "region": {"type": "keyword"},
                "product": {"type": "keyword"},
                "title": {"type": "text", "analyzer": "standard"},
                "amount_cents": {"type": "long"},
                "order_date": {"type": "date"}
              }}
            }
            """);
        request("PUT", index + "/_doc/9001?refresh=wait_for", """
            {"region":"华东","product":"机械键盘","title":"Mechanical Keyboard","amount_cents":29900,"order_date":"2026-09-01"}
            """);
        request("PUT", index + "/_doc/9002?refresh=wait_for", """
            {"region":"华北","product":"无线鼠标","title":"Wireless Mouse","amount_cents":17900,"order_date":"2026-09-02"}
            """);
        request("PUT", index + "/_doc/9003?refresh=wait_for", """
            {"region":"华东","product":"机械键盘","title":"Wireless Mechanical Keyboard","amount_cents":29900,"order_date":"2026-09-03"}
            """);
        request("GET", index + "/_doc/9002", "");
        request("POST", index + "/_analyze", """
            {"field":"title","text":"Wireless Mechanical Keyboard"}
            """);
        request("POST", index + "/_search", """
            {
              "query": {"bool": {
                "must": [{"match":{"title":"wireless"}}],
                "filter": [{"term":{"region":"华东"}},{"range":{"amount_cents":{"gte":20000}}}]
              }}
            }
            """);
        request("POST", index + "/_search", """
            {
              "size": 0,
              "aggs": {
                "by_region": {"terms":{"field":"region","size":10},
                  "aggs":{"sales":{"sum":{"field":"amount_cents"}}}},
                "total": {"sum":{"field":"amount_cents"}}
              }
            }
            """);
        request("POST", index + "/_update/9002?refresh=wait_for", """
            {"doc":{"title":"Wireless Optical Mouse"}}
            """);
        request("GET", index + "/_doc/9002", "");
    }
}
