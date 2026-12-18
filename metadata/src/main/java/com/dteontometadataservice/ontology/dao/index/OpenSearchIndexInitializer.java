package com.dteontometadataservice.ontology.dao.index;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

@Component
public class OpenSearchIndexInitializer {
    private final OpenSearchIndexDaoRouter router;

    public OpenSearchIndexInitializer(OpenSearchIndexDaoRouter router) {
        this.router = router;
    }

    @PostConstruct
    public void initIndicesAsync() {
        Thread thread = new Thread(router::initAllIndices, "ontology-index-initializer");
        thread.setDaemon(true);
        thread.start();
    }
}
