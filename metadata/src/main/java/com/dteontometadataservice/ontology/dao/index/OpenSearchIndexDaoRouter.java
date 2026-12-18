package com.dteontometadataservice.ontology.dao.index;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.suava.exception.ServiceExceptionManager;
import com.dteontometadataservice.ontology.constants.OntologyErrorCode;
import java.util.*;
import com.dteontometadataservice.ontology.dao.*;
import com.dteontometadataservice.ontology.dao.entity.OntologyDO;
import org.opensearch.action.admin.indices.alias.IndicesAliasesRequest.AliasActions;
import org.springframework.stereotype.Component;
import org.slf4j.*;

@Component
@SuppressWarnings("unchecked")
public class OpenSearchIndexDaoRouter {
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenSearchIndexDaoRouter.class);
    private final OpenSearchClientProvider provider;
    private final Map<String, IOpenSearchIndexDao<?>> daos = new LinkedHashMap<>();

    public OpenSearchIndexDaoRouter(OpenSearchClientProvider provider,
            OpenSearchOntologyIndexDao ontologyDao,
            OpenSearchObjectIndexDao objectDao,
            OpenSearchSharedPropertyIndexDao sharedpropertyDao,
            OpenSearchValueTypeIndexDao valuetypeDao,
            OpenSearchMetricIndexDao metricDao,
            OpenSearchRelationIndexDao relationDao) {
        this.provider = provider;
        register(ontologyDao);
        register(objectDao);
        register(sharedpropertyDao);
        register(valuetypeDao);
        register(metricDao);
        register(relationDao);
    }

    private void register(IOpenSearchIndexDao<?> dao) {
        daos.put(dao.getType(), dao);
    }

    public IOpenSearchIndexDao<?> get(String type) throws ServiceException {
        var dao = daos.get(type);
        if (dao == null) throw ServiceExceptionManager.getInternalHostErrorException(
            OntologyErrorCode.MODEL_TYPE_ERROR.getId(), new String[]{"unknown model type: " + type});
        return dao;
    }

    public List<IOpenSearchIndexDao<?>> getAll() {
        return List.copyOf(daos.values());
    }

    public <T> int bulkInsertDocuments(String type, String version, List<T> documents) throws ServiceException {
        return ((IOpenSearchIndexDao<T>)get(type)).bulkInsertDocuments(version, documents);
    }

    public <T> List<T> queryAllDocuments(String type) throws ServiceException {
        return ((IOpenSearchIndexDao<T>)get(type)).queryAllDocuments();
    }

    public OntologyDO queryActiveOntology() throws ServiceException {
        return ((OpenSearchOntologyIndexDao)get(OpenSearchUtils.TYPE_ONTOLOGY)).queryActiveOntology();
    }

    public void initAllIndices() {
        for (var dao : daos.values()) {
            try { dao.createIndex(); }
            catch (Exception e) { LOGGER.error("init index [{}] failed", dao.getType(), e); }
        }
    }

    public void createVersionIndices(String version) throws ServiceException {
        for (var dao : daos.values()) {
            if (!dao.createVersionIndex(version)) throw ServiceExceptionManager.getInternalHostErrorException(
                OntologyErrorCode.OPENSEARCH_INDEX_ERROR.getId(),
                new String[]{"create version index failed: " + dao.getIndexName(version)});
        }
    }

    public boolean deleteIndices(Collection<String> versions) throws ServiceException {
        if (versions == null || versions.isEmpty()) return true;
        List<String> names = new ArrayList<>();
        for (String v : versions) for (var dao : daos.values()) names.add(dao.getIndexName(v));
        return provider.deleteIndices(names);
    }

    public boolean switchAliases(String version) throws ServiceException {
        List<AliasActions> actions = new ArrayList<>();
        for (var dao : daos.values()) {
            String index = dao.getIndexName(version), alias = dao.getAlias();
            String old = provider.getIndexByAlias(alias);
            if (old != null && !old.equals(index))
                actions.add(new AliasActions(AliasActions.Type.REMOVE).index(old).alias(alias));
            actions.add(new AliasActions(AliasActions.Type.ADD).index(index).alias(alias));
        }
        return provider.updateAliases(actions);
    }

    public Map<String,String> getActiveVersions() throws ServiceException {
        Map<String,String> versions = new LinkedHashMap<>();
        for (var dao : daos.values()) {
            String version = dao.getActiveVersion();
            if (version != null) versions.put(dao.getType(), version);
        }
        return versions;
    }

    public void deleteOldIndices(Map<String,String> oldVersions, String currentVersion) {
        Set<String> stale = new LinkedHashSet<>(oldVersions.values());
        stale.remove(currentVersion);
        if (stale.isEmpty()) return;
        try {
            if (!deleteIndices(stale)) LOGGER.warn("clean old indices failed: {}", stale);
        } catch (Exception e) {
            LOGGER.warn("clean old indices failed: {}", stale, e);
        }
    }
}
