/* Copyright (c) Huawei Technologies Co., Ltd. 2025-2025. All rights reserved. */
package com.dteontometadataservice.ontology.healthcheck;

import com.huawei.cloudsop.cavalry.toolkit.http.probe.IProbe;
import org.springframework.stereotype.Component;

@Component
public class OntologyProbeImpl implements IProbe {
    public boolean isReadable() {
        return HealthCheckHelper.getHealthCheckManagerResult();
    }

    public boolean isAlive() {
        return true;
    }
}
