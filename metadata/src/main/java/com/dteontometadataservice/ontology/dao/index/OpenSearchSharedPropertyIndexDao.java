package com.dteontometadataservice.ontology.dao.index;

import com.dteontometadataservice.ontology.dao.OpenSearchClientProvider;
import com.dteontometadataservice.ontology.dao.OpenSearchUtils;
import com.dteontometadataservice.ontology.dao.entity.SharedPropertyDO;
import org.springframework.stereotype.Component;

@Component
public class OpenSearchSharedPropertyIndexDao extends AbstractOpenSearchIndexDao<SharedPropertyDO> {
    public OpenSearchSharedPropertyIndexDao(OpenSearchClientProvider provider) {
        super(provider);
    }

    @Override
    public String getType() {
        return OpenSearchUtils.TYPE_SHARED_PROPERTY;
    }

    @Override
    protected Class<SharedPropertyDO> getDocumentClass() {
        return SharedPropertyDO.class;
    }
}
