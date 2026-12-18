package com.dteontometadataservice.ontology.dao.index;

import com.dteontometadataservice.ontology.dao.OpenSearchClientProvider;
import com.dteontometadataservice.ontology.dao.OpenSearchUtils;
import com.dteontometadataservice.ontology.dao.entity.ValueTypeDO;
import org.springframework.stereotype.Component;

@Component
public class OpenSearchValueTypeIndexDao extends AbstractOpenSearchIndexDao<ValueTypeDO> {
    public OpenSearchValueTypeIndexDao(OpenSearchClientProvider provider) {
        super(provider);
    }

    @Override
    public String getType() {
        return OpenSearchUtils.TYPE_VALUE_TYPE;
    }

    @Override
    protected Class<ValueTypeDO> getDocumentClass() {
        return ValueTypeDO.class;
    }
}
