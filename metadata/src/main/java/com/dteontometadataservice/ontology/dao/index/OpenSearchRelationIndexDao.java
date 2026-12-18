package com.dteontometadataservice.ontology.dao.index;

import com.dteontometadataservice.ontology.dao.OpenSearchClientProvider;
import com.dteontometadataservice.ontology.dao.OpenSearchUtils;
import com.dteontometadataservice.ontology.dao.entity.RelationDO;
import org.springframework.stereotype.Component;

@Component
public class OpenSearchRelationIndexDao extends AbstractOpenSearchIndexDao<RelationDO> {
    public OpenSearchRelationIndexDao(OpenSearchClientProvider provider) {
        super(provider);
    }

    @Override
    public String getType() {
        return OpenSearchUtils.TYPE_RELATION;
    }

    @Override
    protected Class<RelationDO> getDocumentClass() {
        return RelationDO.class;
    }
}
