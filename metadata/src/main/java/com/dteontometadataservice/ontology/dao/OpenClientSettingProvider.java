package com.dteontometadataservice.ontology.dao;

import com.huawei.cloudsop.opensearch.client.gapi.*;

public class OpenClientSettingProvider implements IOpenClientSettingProvider {
    private final SSLSettingProvider sslSettingProvider = new SSLSettingProvider();
    private final ConnectSettingProvider connectSettingProvider = new ConnectSettingProvider();

    public ISSLSettingProvider getSSLSettingProvider() {
        return sslSettingProvider;
    }

    public IConnectionConfigProvider getConnectSettingProvider() {
        return connectSettingProvider;
    }

    public static class ConnectSettingProvider implements IConnectionConfigProvider {
        public int getConnectionDuration() { return 30000; }
        public int getSocketDuration() { return 30000; }
        public int getRequestSubmissionTimeout() { return 30000; }
        public int getMaxConnectionCapacity() { return 30; }
        public int getMaxRouteConnections() { return 10; }
        public int getRetryAttemptLimit() { return 3; }
    }
}
