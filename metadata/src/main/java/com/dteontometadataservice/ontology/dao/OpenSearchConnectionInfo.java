package com.dteontometadataservice.ontology.dao;

import lombok.Getter;

@Getter
public class OpenSearchConnectionInfo {
    private final String host;
    private final int port;

    public OpenSearchConnectionInfo(String host, int port) {
        this.host = host;
        this.port = port;
    }
}
