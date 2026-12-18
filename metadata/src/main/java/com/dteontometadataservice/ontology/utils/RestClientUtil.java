package com.dteontometadataservice.ontology.utils;

import com.huawei.cloudsop.odae.common.client.http.RestInvoker;

public class RestClientUtil {
    public static String getIRRequest(String name, String url) {
        RestInvoker restInvoker = new RestInvoker(name);
        restInvoker.setDefaultHeader();
        restInvoker.setUrl(url);
        restInvoker.setHttps(false);
        return restInvoker.get();
    }
}
