package com.dteontometadataservice.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.cloudsop.dteontometadataservice.delegate.SemanticBatchImportServiceDelegate;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Lazy;
import com.dteontometadataservice.ontology.model.*;
import com.dteontometadataservice.ontology.service.*;
import java.util.*;
import static com.dteontometadataservice.ontology.impl.SemanticDelegateHelper.*;

@Component
@Lazy
public class SemanticBatchImportServiceDelegateImpl implements SemanticBatchImportServiceDelegate {
    private final BatchImportService batchImportService;

    public SemanticBatchImportServiceDelegateImpl(BatchImportService batchImportService) {
        this.batchImportService = batchImportService;
    }

    public String startBatchImport(HttpContext context, String request) {
        try {
            var body = jsonToMap(request);
            String name = getStr(body, "ontologyName", "default_ontology").trim();
            String root = getStr(body, "rootPath", "/opt/technical/Spider2/spider2-lite/resource/databases/sqlite").trim();
            if (name.isBlank() || root.isBlank())
                return successJson(Map.of("success", false, "message", "本体名和数据源根目录不能为空"));
            String id = batchImportService.startBatch(name, root);
            return successJson(Map.of("success", true, "batchId", id));
        } catch (Exception e) {
            return successJson(Map.of("success", false, "message", "启动批量导入失败 " + e));
        }
    }

    public String getBatchImportStatus(HttpContext context, String batchId) {
        return successJson(batchImportService.getStatus(batchId));
    }
}
