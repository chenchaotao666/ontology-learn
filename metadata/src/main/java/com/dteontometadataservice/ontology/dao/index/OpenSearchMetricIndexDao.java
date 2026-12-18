package com.dteontometadataservice.ontology.dao.index;

import com.dteontometadataservice.ontology.dao.OpenSearchClientProvider;
import com.dteontometadataservice.ontology.dao.OpenSearchUtils;
import com.dteontometadataservice.ontology.dao.entity.MetricDO;
import org.springframework.stereotype.Component;

@Component
public class OpenSearchMetricIndexDao extends AbstractOpenSearchIndexDao<MetricDO> {
    public OpenSearchMetricIndexDao(OpenSearchClientProvider provider) {
        super(provider);
    }

    @Override
    public String getType() {
        return OpenSearchUtils.TYPE_METRIC;
    }

    @Override
    protected Class<MetricDO> getDocumentClass() {
        return MetricDO.class;
    }
}
