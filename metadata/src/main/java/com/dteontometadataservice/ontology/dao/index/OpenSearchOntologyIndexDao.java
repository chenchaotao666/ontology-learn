package com.dteontometadataservice.ontology.dao.index;

import com.dteontometadataservice.ontology.dao.OpenSearchClientProvider;
import com.dteontometadataservice.ontology.dao.OpenSearchUtils;
import com.dteontometadataservice.ontology.dao.entity.OntologyDO;
import org.springframework.stereotype.Component;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import java.util.List;

@Component
public class OpenSearchOntologyIndexDao extends AbstractOpenSearchIndexDao<OntologyDO> {
    public OpenSearchOntologyIndexDao(OpenSearchClientProvider provider) {
        super(provider);
    }

    @Override
    public String getType() {
        return OpenSearchUtils.TYPE_ONTOLOGY;
    }

    @Override
    protected Class<OntologyDO> getDocumentClass() {
        return OntologyDO.class;
    }

    public OntologyDO queryActiveOntology() throws ServiceException {
        List<OntologyDO> ontologies = queryAllDocuments();
        return ontologies.isEmpty() ? null : ontologies.get(0);
    }
}
