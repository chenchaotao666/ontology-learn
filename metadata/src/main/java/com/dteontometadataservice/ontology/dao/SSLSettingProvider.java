package com.dteontometadataservice.ontology.dao;

import com.huawei.bsp.roa.util.SslContextFactoryHelper;
import com.huawei.bsp.ssl.SSLOption;
import com.huawei.cloudsop.opensearch.client.gapi.ISSLSettingProvider;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.slf4j.*;
import javax.net.ssl.SSLContext;

public class SSLSettingProvider implements ISSLSettingProvider {
    private static final Logger LOGGER = LoggerFactory.getLogger(SSLSettingProvider.class);

    public void setSSLConfig() {
        try {
            SslContextFactory sslCtx = SslContextFactoryHelper.create(SSLOption.defaultOption(true));
            SSLContext.setDefault(sslCtx.getSslContext());
        } catch (Exception e) {
            LOGGER.error("SSL configuration initialization failed: {}", e.getMessage(), e);
        }
    }
}
