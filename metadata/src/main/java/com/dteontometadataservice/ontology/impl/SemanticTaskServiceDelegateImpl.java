package com.dteontometadataservice.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontometadataservice.delegate.SemanticTaskServiceDelegate;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Lazy;
import com.dteontometadataservice.ontology.model.*;
import com.dteontometadataservice.ontology.service.*;
import java.util.*;
import static com.dteontometadataservice.ontology.impl.SemanticDelegateHelper.*;

@Component
@Lazy
public class SemanticTaskServiceDelegateImpl implements SemanticTaskServiceDelegate {
    private final TaskStore taskStore;
    private final OntologyImportService ontologyImportService;

    public SemanticTaskServiceDelegateImpl(TaskStore taskStore, OntologyImportService ontologyImportService) {
        this.taskStore = taskStore;
        this.ontologyImportService = ontologyImportService;
    }

    public String listTasks(HttpContext context) {
        List<Map<String,Object>> list = new ArrayList<>();
        for (var t : taskStore.list()) {
            Map<String,Object> m = new LinkedHashMap<>();
            m.put("id", t.id);
            m.put("ontologyName", t.ontologyName);
            m.put("createTime", taskStore.fmtTime(t.createTime));
            m.put("status", t.status);
            if (t.result != null && t.result.qualityReport != null) {
                var q = t.result.qualityReport;
                m.put("objects", q.objectCount);
                m.put("fields", q.fieldCount);
                m.put("relations", q.relationCount);
                m.put("metrics", q.metricCount);
            }
            list.add(m);
        }
        return successJson(list);
    }

    public String getTask(HttpContext context, String taskId) {
        var opt = taskStore.get(taskId);
        return opt.isEmpty() ? errorJson(404, "任务不存在") : successJson(opt.get().result);
    }

    public String deleteTask(HttpContext context, String taskId) {
        return successJson(Map.of("success", taskStore.delete(taskId)));
    }

    public String downloadTask(HttpContext context, String taskId) {
        var opt = taskStore.get(taskId);
        if (opt.isEmpty()) return errorJson(404, "任务不存在");
        try {
            byte[] bytes = mapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(opt.get().result);
            context.setResponseHeader("Content-Disposition", "attachment; filename=ontology_" + taskId + ".json");
            context.setResponseHeader("Content-Type", "application/json");
            context.setResponseStatus(200);
            var out = context.getHttpServletResponse().getOutputStream();
            out.write(bytes);
            out.flush();
            return null;
        } catch (Exception e) {
            return errorJson(500, "下载失败 " + e.getMessage());
        }
    }

    public String importToManager(HttpContext context, String taskId) {
        var opt = taskStore.get(taskId);
        if (opt.isEmpty()) return successJson(Map.of("success", false, "message", "任务不存在"));
        try {
            return successJson(ontologyImportService.importToManager(opt.get().result));
        } catch (Exception e) {
            return successJson(Map.of("success", false, "message", "导入失败 " + e));
        }
    }
}
