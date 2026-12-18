/* Copyright (c) Huawei Technologies Co., Ltd. 2025-2025. All rights reserved. */
package com.dteontometadataservice.ontology.healthcheck;

import com.huawei.bsp.healthcheck.HealthCheckManager;
import com.huawei.cloudsop.odae.common.util.ModeUtil;
import org.slf4j.*;

public final class HealthCheckHelper {
    private static final Logger LOGGER = LoggerFactory.getLogger(HealthCheckHelper.class);

    private HealthCheckHelper() {}

    public static boolean getHealthCheckManagerResult() {
        if (ModeUtil.isContainer()) {
            boolean result = HealthCheckManager.getInstance().isOverallHealthy();
            if (!result) LOGGER.error("health dependency check failed!");
            return result;
        }
        return true;
    }
}
