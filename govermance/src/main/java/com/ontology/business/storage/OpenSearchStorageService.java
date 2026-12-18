package com.ontology.business.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import javax.net.ssl.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.ontology.business.storage.OntologyStorageService.JSON;

@Service
@SuppressWarnings("unchecked")
public class OpenSearchStorageService {
    private static final List<String> INDICES = List.of("ontology", "ontology_object", "ontology_relation",
            "ontology_metric", "ontology_action", "ontology_runbook");
    @Value("${opensearch.host:127.0.0.1}") private String host;
    @Value("${opensearch.port:9200}") private int port;
    @Value("${opensearch.scheme:https}") private String scheme;
    @Value("${opensearch.username:}") private String username;
    @Value("${opensearch.password:}") private String password;
    @Value("${opensearch.ssl.cert-path:}") private String certPath;
    @Value("${opensearch.ssl.key-path:}") private String keyPath;
    @Value("${opensearch.ssl.key-password:}") private String keyPassword;
    @Value("${opensearch.ssl.ca-cert-path:}") private String caCertPath;
    @Value("${opensearch.ssl.truststore-path:}") private String truststorePath;
    @Value("${opensearch.ssl.truststore-password:}") private String truststorePassword;
    @Value("${opensearch.ssl.truststore-type:PEM}") private String truststoreType;
    private HttpClient httpClient;
    private boolean useCertAuth;

    @PostConstruct
    public void init() throws Exception {
        useCertAuth = !certPath.isBlank() && !keyPath.isBlank();
        var builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10));
        if (useCertAuth || !caCertPath.isBlank() || !truststorePath.isBlank())
            builder.sslContext(buildClientSSLContext());
        httpClient = builder.build();
    }

    private SSLContext buildClientSSLContext() throws Exception {
        var factory = CertificateFactory.getInstance("X.509");
        KeyManager[] keys = null;
        TrustManager[] trust = null;
        if (useCertAuth) {
            var ks = KeyStore.getInstance("PKCS12");
            ks.load(null, null);
            try (var in = Files.newInputStream(Path.of(certPath))) {
                var chain = factory.generateCertificates(in).toArray(java.security.cert.Certificate[]::new);
                String pem = Files.readString(Path.of(keyPath)).replaceAll("-----[^-]+-----|\\s", "");
                var key = KeyFactory.getInstance(chain[0].getPublicKey().getAlgorithm())
                        .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
                ks.setKeyEntry("client", key, keyPassword.toCharArray(), chain);
            }
            var km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            km.init(ks, keyPassword.toCharArray());
            keys = km.getKeyManagers();
        }
        String path = caCertPath.isBlank() ? truststorePath : caCertPath;
        if (!path.isBlank()) {
            boolean pem = !caCertPath.isBlank() || truststoreType.equalsIgnoreCase("PEM");
            var ks = KeyStore.getInstance(pem ? "PKCS12" : truststoreType);
            try (var in = Files.newInputStream(Path.of(path))) {
                if (pem) {
                    ks.load(null, null);
                    int i=0;
                    for (var cert : factory.generateCertificates(in)) ks.setCertificateEntry("trust"+i++,cert);
                } else ks.load(in, truststorePassword.toCharArray());
            }
            var tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tm.init(ks);
            trust = tm.getTrustManagers();
        }
        var context = SSLContext.getInstance("TLS");
        context.init(keys,trust,null);
        return context;
    }

    private Map<String,Object> request(String method, String index, String suffix, Object body) {
        if (!INDICES.contains(index)) throw new IllegalArgumentException(index);
        var req = HttpRequest.newBuilder(URI.create(scheme+"://"+host+":"+port+"/"+index+suffix))
                .timeout(Duration.ofSeconds(30)).header("Content-Type","application/json");
        if (!useCertAuth && !username.isBlank())
            req.header("Authorization","Basic "+Base64.getEncoder().encodeToString((username+":"+password).getBytes(UTF_8)));
        req.method(method, body==null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        try {
            var response = httpClient.send(req.build(),HttpResponse.BodyHandlers.ofString());
            if (response.statusCode()==404 && !method.equals("PUT")) return Map.of();
            if (response.statusCode()/100!=2) throw new IllegalStateException(index+" HTTP "+response.statusCode());
            return JSON.readValue(response.body(), Map.class);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private String doc(String id) {
        if (!id.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException(id);
        return "/_doc/"+id;
    }

    public boolean save(String index, String id, Map<String,Object> data) {
        return request("PUT",index,doc(id)+"?refresh=wait_for",data).containsKey("result");
    }

    public Map<String,Object> get(String index, String id) {
        return (Map<String,Object>)request("GET",index,doc(id),null).get("_source");
    }

    public boolean delete(String index, String id) {
        return "deleted".equals(request("DELETE",index,doc(id)+"?refresh=wait_for",null).get("result"));
    }

    public List<Map<String,Object>> search(String index, Map<String,Object> query, int from, int size) {
        var result = request("POST",index,"/_search",Map.of("query",query,"from",from,"size",size));
        if (result.isEmpty()) return List.of();
        var hits = (List<Map<String,Object>>)((Map<?,?>)result.get("hits")).get("hits");
        return hits.stream().map(h -> (Map<String,Object>)h.get("_source")).toList();
    }

    public long count(String index, Map<String,Object> query) {
        return ((Number)request("POST",index,"/_count",Map.of("query",query)).getOrDefault("count",0)).longValue();
    }

    public Map<String,Object> buildSearchQuery(String ontologyId, String keyword, List<String> fields) {
        List<Object> must = new ArrayList<>();
        if (ontologyId!=null && !ontologyId.isBlank()) must.add(Map.of("term",Map.of("ontologyId",ontologyId)));
        if (keyword!=null && !keyword.isBlank()) must.add(Map.of("multi_match",Map.of("query",keyword,"fields",fields)));
        return Map.of("bool",Map.of("must",must,"must_not",Map.of("exists",Map.of("field","deletedAt"))));
    }

    public Map<String,Object> buildOntologyQuery(String ontologyId) {
        return buildSearchQuery(ontologyId,null,List.of());
    }

    public List<Map<String,Object>> findAll(String index, String ontologyId) {
        return search(index,buildOntologyQuery(ontologyId),0,10000);
    }

    public Map<String,Object> getMapping(String index) {
        return request("GET",index,"/_mapping",null);
    }

    public List<Map<String,Object>> getIndexStatus() {
        List<Map<String,Object>> result = new ArrayList<>();
        for (String index : INDICES) {
            try {
                result.add(Map.of("index",index,"exists",!getMapping(index).isEmpty(),
                        "count",count(index,Map.of("match_all",Map.of()))));
            } catch (RuntimeException e) {
                result.add(Map.of("index",index,"error",e.toString()));
            }
        }
        return result;
    }

    private Map<String,Object> buildIndexBody(String index) {
        Map<String,Object> props = new LinkedHashMap<>();
        for (String key : List.of("id","ontologyId","from","to","status"))
            props.put(key,Map.of("type","keyword"));
        for (String key : List.of("properties","tags","ai_context","fields","fields_mapping","direction_label",
                "inputSchema","output_schema","executor","steps","observations","type_params","knowledge","automations"))
            props.put(key,Map.of("type","object","enabled",false));
        return Map.of("settings",Map.of("index.mapping.total_fields.limit",5000,"number_of_shards",1,
                "number_of_replicas",0),"mappings",Map.of("properties",props));
    }

    // 仅显式调用时重建索引，启动不删除数据。
    public Map<String,Object> recreateIndex(String index) {
        if (!getMapping(index).isEmpty()) request("DELETE",index,"",null);
        return request("PUT",index,"",buildIndexBody(index));
    }

    public Map<String,Object> recreateAllIndexes() {
        Map<String,Object> result = new LinkedHashMap<>();
        for (String index : INDICES) result.put(index,recreateIndex(index));
        return result;
    }
}
