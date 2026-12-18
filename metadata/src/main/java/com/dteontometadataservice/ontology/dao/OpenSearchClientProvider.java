package com.dteontometadataservice.ontology.dao;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.suava.exception.ServiceExceptionManager;
import com.dteontometadataservice.ontology.constants.OntologyErrorCode;
import java.util.*;
import com.dteontometadataservice.ontology.utils.RestClientUtil;
import com.huawei.cloudsop.opensearch.client.api.*;
import org.opensearch.action.admin.indices.alias.IndicesAliasesRequest;
import org.opensearch.action.admin.indices.alias.get.GetAliasesRequest;
import org.opensearch.action.admin.indices.delete.DeleteIndexRequest;
import org.opensearch.action.admin.indices.settings.put.UpdateSettingsRequest;
import org.opensearch.action.bulk.*;
import org.opensearch.action.search.*;
import org.opensearch.action.support.WriteRequest;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.indices.CreateIndexRequest;
import org.opensearch.common.settings.Settings;
import org.springframework.stereotype.Component;
import org.slf4j.*;
import static com.dteontometadataservice.ontology.constants.OntologyErrorCode.*;

@Component
public class OpenSearchClientProvider {
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenSearchClientProvider.class);
    // 视频 00:46 附近有重影，需核实服务名、路径和客户端 SDK 签名。
    private static final String OS_MASTER_IR = "dte.opensearch.host";
    private static final String OS_MASTER_DOMAIN = "/rest/searchservice/v1/master/opensearch";
    private final OpenClientSettingProvider openClientSettingProvider = new OpenClientSettingProvider();
    private volatile OpenSearchClient client;
    private int currentIndex;

    public OpenSearchClient getClient() throws ServiceException {
        if (client == null) {
            synchronized (this) {
                if (client == null) client = buildClient(fetchConnectionInfo());
            }
        }
        return client;
    }

    private OpenSearchClient buildClient(OpenSearchConnectionInfo info) throws ServiceException {
        try {
            OpenSearchClient restClient = (OpenSearchClient) OpenSearchClientFactory.createOSRestClient(
                info.getHost(), info.getPort(), openClientSettingProvider);
            if (!restClient.getClusterManager().isConnected()) throw new IllegalStateException("opensearch not connected");
            return restClient;
        } catch (Exception e) {
            throw error(OPENSEARCH_ERROR, e);
        }
    }

    public OpenSearchConnectionInfo fetchConnectionInfo() throws ServiceException {
        try {
            String response = RestClientUtil.getIRRequest(OS_MASTER_IR, OS_MASTER_DOMAIN);
            var nodes = JsonHelper.toListOfMap(response);
            if (nodes == null || nodes.isEmpty()) throw new IllegalStateException("no available opensearch node");
            int index = currentIndex % nodes.size();
            String host = nodes.get(index).get("hostIp");
            String port = nodes.get(index).get("port");
            if (host == null || port == null) throw new IllegalStateException("opensearch node ip/port is null");
            currentIndex = (index + 1) % nodes.size();
            return new OpenSearchConnectionInfo(host, Integer.parseInt(port));
        } catch (Exception e) {
            throw error(OPENSEARCH_ERROR, e);
        }
    }

    public boolean testConnection() {
        try {
            if (getClient().getClusterManager().isConnected()) return true;
        } catch (Exception e) {
            LOGGER.warn("opensearch connection is not ready: {}", e.getMessage());
        }
        client = null;
        return false;
    }

    public boolean isIndexExists(String indexName) throws ServiceException {
        try {
            return getClient().getIndexManager().isIndexExists(new String[]{indexName}, null, RequestOptions.DEFAULT);
        } catch (Exception e) {
            throw error(OPENSEARCH_INDEX_ERROR, e);
        }
    }

    @SuppressWarnings("unchecked")
    public boolean createIndex(String indexName, Map<String,Object> definition) {
        try {
            CreateIndexRequest request = new CreateIndexRequest(indexName);
            if (definition != null) {
                if (definition.get("mappings") != null) request.mapping((Map<String,Object>)definition.get("mappings"));
                if (definition.get("settings") != null) request.settings((Map<String,Object>)definition.get("settings"));
            }
            return getClient().getIndexManager().createIndex(request, RequestOptions.DEFAULT);
        } catch (Exception e) {
            LOGGER.error("create index failed", e);
            return false;
        }
    }

    public void updateSettings(String indexName, Map<String,Object> settings) throws ServiceException {
        try {
            var request = new UpdateSettingsRequest(indexName).settings(Settings.builder().loadFromMap(settings));
            getClient().getRestHighLevelClient().indices().putSettings(request, RequestOptions.DEFAULT);
        } catch (Exception e) {
            throw error(OPENSEARCH_INDEX_ERROR, e);
        }
    }

    public boolean deleteIndices(Collection<String> indexNames) throws ServiceException {
        if (indexNames == null || indexNames.isEmpty()) return true;
        List<String> existing = new ArrayList<>();
        for (String name : indexNames) if (isIndexExists(name)) existing.add(name);
        if (existing.isEmpty()) return true;
        try {
            getClient().getRestHighLevelClient().indices().delete(
                new DeleteIndexRequest(existing.toArray(new String[0])), RequestOptions.DEFAULT);
            return true;
        } catch (Exception e) {
            throw error(OPENSEARCH_INDEX_ERROR, e);
        }
    }

    public boolean updateAliases(Collection<IndicesAliasesRequest.AliasActions> actions) {
        if (actions == null || actions.isEmpty()) return false;
        try {
            var request = new IndicesAliasesRequest();
            actions.forEach(request::addAliasAction);
            getClient().getRestHighLevelClient().indices().updateAliases(request, RequestOptions.DEFAULT);
            return true;
        } catch (Exception e) {
            LOGGER.error("update aliases failed", e);
            return false;
        }
    }

    public String getIndexByAlias(String alias) throws ServiceException {
        try {
            var response = getClient().getRestHighLevelClient().indices()
                .getAlias(new GetAliasesRequest(alias), RequestOptions.DEFAULT);
            if (response == null || response.getAliases() == null) return null;
            return response.getAliases().keySet().stream().findFirst().orElse(null);
        } catch (Exception e) {
            throw error(OPENSEARCH_INDEX_ERROR, e);
        }
    }

    public BulkResponse bulkDocuments(BulkRequest request) throws ServiceException {
        try {
            return getClient().getDocumentManager().bulkDocuments(
                request.setRefreshPolicy(WriteRequest.RefreshPolicy.IMMEDIATE), RequestOptions.DEFAULT);
        } catch (Exception e) {
            throw error(OPENSEARCH_BULK_ERROR, e);
        }
    }

    public SearchResponse executeSearch(SearchRequest request) throws ServiceException {
        try {
            return getClient().getSearchManager().executeSearch(request, RequestOptions.DEFAULT);
        } catch (Exception e) {
            throw error(OPENSEARCH_QUERY_ERROR, e);
        }
    }

    private ServiceException error(OntologyErrorCode code, Exception e) {
        return ServiceExceptionManager.getInternalHostErrorException(code.getId(), new String[]{e.getMessage()});
    }
}
