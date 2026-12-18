package com.ontology.graph.impl;

import static com.ontology.graph.impl.GraphDelegateHelper.*;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontographservice.delegate.HistoryGraphServiceDelegate;
import com.ontology.graph.service.QueryHistoryService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Lazy
@Component
public class HistoryGraphServiceDelegateImpl implements HistoryGraphServiceDelegate {
    @Autowired private QueryHistoryService history;

    @Override
    public String listHistory(HttpContext context, int limit) throws ServiceException {
        try {
            return successJson(history.recent(limit <= 0 ? 100 : limit));
        } catch (Exception e) {
            return errorJson("listHistory 失败 " + e.getMessage());
        }
    }

    @Override
    public String clearHistory(HttpContext context) throws ServiceException {
        try {
            history.clear();
            return successJson(null, "已清空");
        } catch (Exception e) {
            return errorJson("clearHistory 失败 " + e.getMessage());
        }
    }
}
