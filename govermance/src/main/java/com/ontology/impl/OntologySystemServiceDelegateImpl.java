package com.ontology.impl;

import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
import com.huawei.cloudsop.dteontologygovernanceservice.delegate.OntologySystemServiceDelegate;
import com.ontology.bean.*;
import com.ontology.business.storage.*;
import com.ontology.common.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.ontology.impl.DelegateHelper.*;

@Component
@Lazy
public class OntologySystemServiceDelegateImpl implements OntologySystemServiceDelegate {
    @Autowired private OntologyStorageService storage;
    @Autowired private OpenSearchStorageService osService;
    private static final java.nio.file.Path UPLOAD_FILE=java.nio.file.Path.of("uploads","latest_upload");

    @Override
    public String exportFullYaml(HttpContext context, String ontologyName) throws ServiceException {
        try {
            var data=storage.buildFullData(getOntologyIdByName(storage,ontologyName));
            byte[] bytes=new org.yaml.snakeyaml.Yaml().dump(data).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return successJson(Map.of("fileName",ontologyName+"_full.yaml","format","yaml",
                    "encoding","base64","content",Base64.getEncoder().encodeToString(bytes)));
        } catch (Exception e) {
            return errorJson(500, "exportFullYaml 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String exportFullJson(HttpContext context, String ontologyName) throws ServiceException {
        try {
            var data=storage.buildFullData(getOntologyIdByName(storage,ontologyName));
            byte[] bytes=mapper().writeValueAsBytes(data);
            return successJson(Map.of("fileName",ontologyName+"_full.json","format","json",
                    "encoding","base64","content",Base64.getEncoder().encodeToString(bytes)));
        } catch (Exception e) {
            return errorJson(500, "exportFullJson 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String importFullYaml(HttpContext context) throws ServiceException {
        try {
            byte[] bytes=context.getHttpServletRequest().getInputStream().readAllBytes();
            var yaml=new org.yaml.snakeyaml.Yaml(new org.yaml.snakeyaml.constructor.SafeConstructor(new org.yaml.snakeyaml.LoaderOptions()));
            Object data=yaml.load(new java.io.ByteArrayInputStream(bytes));
            return successJson(storage.importOntologyJson(mapper().writeValueAsBytes(data)));
        } catch (Exception e) {
            return errorJson(500, "importFullYaml 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String uploadFile(HttpContext context) throws ServiceException {
        try {
            byte[] bytes=context.getHttpServletRequest().getInputStream().readAllBytes();
            java.nio.file.Files.createDirectories(UPLOAD_FILE.getParent());
            java.nio.file.Files.write(UPLOAD_FILE,bytes);
            return successJson(Map.of("fileName",UPLOAD_FILE.getFileName().toString(),"size",bytes.length,"path",UPLOAD_FILE.toAbsolutePath().toString()));
        } catch (Exception e) {
            return errorJson(500, "uploadFile 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String downloadFile(HttpContext context) throws ServiceException {
        try {
            if (!java.nio.file.Files.exists(UPLOAD_FILE)) return errorJson(404,"没有可下载的文件");
            byte[] bytes=java.nio.file.Files.readAllBytes(UPLOAD_FILE);
            return successJson(Map.of("fileName",UPLOAD_FILE.getFileName().toString(),"size",bytes.length,
                    "encoding","base64","content",Base64.getEncoder().encodeToString(bytes)));
        } catch (Exception e) {
            return errorJson(500, "downloadFile 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String getIndexStatus(HttpContext context) throws ServiceException {
        try {
            return successJson(osService.getIndexStatus());
        } catch (Exception e) {
            return errorJson(500, "getIndexStatus 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String reindexAll(HttpContext context) throws ServiceException {
        try {
            return successJson(osService.recreateAllIndexes());
        } catch (Exception e) {
            return errorJson(500, "reindexAll 调用失败 " + e.getMessage());
        }
    }

    @Override
    public String reindexSingle(HttpContext context, String indexName) throws ServiceException {
        try {
            return successJson(osService.recreateIndex(indexName));
        } catch (Exception e) {
            return errorJson(500, "reindexSingle 调用失败 " + e.getMessage());
        }
    }
}
