package com.dteontometadataservice.ontology.dao.index;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.suava.exception.ServiceExceptionManager;
import com.dteontometadataservice.ontology.constants.OntologyErrorCode;
import java.util.*;
import com.dteontometadataservice.ontology.dao.*;
import com.dteontometadataservice.ontology.dao.entity.BaseIndexDO;
import com.huawei.cloudsop.suava.utils.TimeUtil;
import org.opensearch.action.bulk.*;
import org.opensearch.action.index.IndexRequest;
import org.opensearch.action.search.*;
import org.opensearch.index.query.QueryBuilders;
import org.opensearch.search.SearchHit;
import org.opensearch.search.builder.SearchSourceBuilder;
import org.slf4j.*;

public abstract class AbstractOpenSearchIndexDao<T> implements IOpenSearchIndexDao<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger(AbstractOpenSearchIndexDao.class);
    private static final long RETRY_DELAY_MS = 5000L;
    protected final OpenSearchClientProvider provider;

    protected AbstractOpenSearchIndexDao(OpenSearchClientProvider provider) {
        this.provider = provider;
    }

    protected abstract Class<T> getDocumentClass();

    public String getIndexName(String version) {
        return OpenSearchUtils.buildIndexName(getType(), version);
    }

    public String getAlias() {
        return OpenSearchUtils.buildAliasName(getType());
    }

    public void createIndex() throws ServiceException {
        while (!isConnected()) TimeUtil.sleepQuietlyInMilliseconds(RETRY_DELAY_MS);
        while (!initIndexIfAbsent()) TimeUtil.sleepQuietlyInMilliseconds(RETRY_DELAY_MS);
    }

    protected boolean initIndexIfAbsent() {
        try {
            String placeholder = getIndexName("bootstrap");
            return provider.isIndexExists(placeholder) || provider.createIndex(placeholder, loadMapping());
        } catch (Exception e) {
            LOGGER.warn("init index [{}] failed, retry later: {}", getType(), e.getMessage());
            return false;
        }
    }

    public boolean isConnected() {
        return provider.testConnection();
    }

    public boolean createVersionIndex(String version) throws ServiceException {
        String index = getIndexName(version);
        return provider.isIndexExists(index) || provider.createIndex(index, loadMapping());
    }

    public int bulkInsertDocuments(String version, List<T> documents) throws ServiceException {
        if (documents == null || documents.isEmpty()) return 0;
        String index = getIndexName(version);
        int failed = documents.size();
        for (int attempt = 0; attempt <= OpenSearchUtils.BULK_MAX_RETRY; attempt++) {
            failed = doBulkInsert(index, documents);
            if (failed == 0) return 0;
            if (attempt < OpenSearchUtils.BULK_MAX_RETRY)
                TimeUtil.sleepQuietlyInMilliseconds(OpenSearchUtils.BULK_BACKOFF_MS << attempt);
        }
        return failed;
    }

    private int doBulkInsert(String index, List<T> documents) throws ServiceException {
        BulkRequest request = new BulkRequest();
        for (T doc : documents)
            request.add(new IndexRequest(index).id(getDocumentId(doc)).source(toDocumentMap(doc)));
        BulkResponse response = provider.bulkDocuments(request);
        if (!response.hasFailures()) return 0;
        int failed = 0;
        for (BulkItemResponse item : response.getItems()) {
            if (item.isFailed()) {
                failed++;
                LOGGER.error("bulk item failed, index={}, reason={}", index, item.getFailureMessage());
            }
        }
        return failed;
    }

    public List<T> queryAllDocuments() throws ServiceException {
        if (provider.getIndexByAlias(getAlias()) == null) return Collections.emptyList();
        SearchSourceBuilder source = new SearchSourceBuilder().query(QueryBuilders.matchAllQuery())
            .size(OpenSearchUtils.MAX_RESULT_WINDOW);
        SearchResponse response = provider.executeSearch(new SearchRequest(getAlias()).source(source));
        if (response.getHits() == null || response.getHits().getHits() == null) return Collections.emptyList();
        List<T> result = new ArrayList<>();
        for (SearchHit hit : response.getHits().getHits())
            result.add(JsonHelper.mapper().convertValue(hit.getSourceAsMap(), getDocumentClass()));
        return result;
    }

    public long getDocumentCount(String version) throws ServiceException {
        String index = getIndexName(version);
        if (!provider.isIndexExists(index)) return 0L;
        SearchSourceBuilder source = new SearchSourceBuilder().query(QueryBuilders.matchAllQuery()).size(0);
        SearchResponse response = provider.executeSearch(new SearchRequest(index).source(source));
        return response.getHits() == null || response.getHits().getTotalHits() == null
            ? 0L : response.getHits().getTotalHits().value;
    }

    public String getActiveVersion() throws ServiceException {
        String index = provider.getIndexByAlias(getAlias());
        return index == null ? null : parseVersion(index);
    }

    protected String getDocumentId(T document) {
        return ((BaseIndexDO) document).getId();
    }

    @SuppressWarnings("unchecked")
    protected Map<String,Object> toDocumentMap(T document) {
        return JsonHelper.mapper().convertValue(document, Map.class);
    }

    protected Map<String,Object> loadMapping() throws ServiceException {
        return JsonHelper.loadResourceAsMap(OpenSearchUtils.buildMappingResourcePath(getType()));
    }

    protected String parseVersion(String index) {
        String prefix = OpenSearchUtils.INDEX_PREFIX + getType() + "_";
        return index.startsWith(prefix) ? index.substring(prefix.length()) : null;
    }
}
