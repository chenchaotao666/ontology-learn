package com.dteontometadataservice.ontology.dao.index;

import com.dteontometadataservice.ontology.dao.OpenSearchClientProvider;
import com.dteontometadataservice.ontology.dao.OpenSearchUtils;
import com.dteontometadataservice.ontology.dao.entity.ObjectDO;
import org.springframework.stereotype.Component;

@Component
public class OpenSearchObjectIndexDao extends AbstractOpenSearchIndexDao<ObjectDO> {
    public OpenSearchObjectIndexDao(OpenSearchClientProvider provider) {
        super(provider);
    }

    @Override
    public String getType() {
        return OpenSearchUtils.TYPE_OBJECT;
    }

    @Override
    protected Class<ObjectDO> getDocumentClass() {
        return ObjectDO.class;
    }
}
