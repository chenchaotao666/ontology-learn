package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import org.springframework.stereotype.Service;
import java.util.concurrent.*;


@Service
public class BatchImportService {
    private final FileIngestService fileIngestService;
    private final OntologyImportService ontologyImportService;
    private final TaskStore taskStore;
    private final Map<String,BatchStatus> batches = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public BatchImportService(FileIngestService files, OntologyImportService service, TaskStore tasks) {
        fileIngestService = files;
        ontologyImportService = service;
        taskStore = tasks;
    }

    public static class SourceResult {
        public String source, error;
        public boolean success;
        public int objectCount, relationCount, metricCount;
    }

    public static class BatchStatus {
        public String batchId, ontologyName, rootPath;
        public volatile String currentSource, status;
        public volatile int total, completed, successCount, failCount;
        public long startTime, endTime;
        public List<SourceResult> results = new CopyOnWriteArrayList<>();
    }

    public String startBatch(String ontologyName, String rootPath) {
        BatchStatus s = new BatchStatus();
        s.batchId = UUID.randomUUID().toString().substring(0, 8);
        s.ontologyName = ontologyName;
        s.rootPath = rootPath;
        s.status = "RUNNING";
        s.startTime = System.currentTimeMillis();
        batches.put(s.batchId, s);
        executor.submit(() -> runBatch(s));
        return s.batchId;
    }

    public BatchStatus getStatus(String batchId) {
        return batches.get(batchId);
    }

    private void runBatch(BatchStatus s) {
        try {
            List<BatchSource> items = fileIngestService.ingestFromPath(s.ontologyName, s.rootPath, true);
            s.total = items.size();
            for (BatchSource item : items) {
                SourceResult sr = new SourceResult();
                sr.source = s.currentSource = item.source;
                if (item.result == null) sr.error = Objects.toString(item.error, "提取结果为空");
                else try {
                    var task = taskStore.create(s.ontologyName + "/" + item.source, "batch-import source: " + item.sourceFile);
                    task.result = item.result;
                    var imp = ontologyImportService.importToManager(item.result);
                    sr.success = Boolean.TRUE.equals(imp.get("success"));
                    sr.objectCount = item.result.objects.size();
                    sr.relationCount = item.result.relations.size();
                    sr.metricCount = item.result.metrics.size();
                    if (!sr.success) sr.error = Objects.toString(imp.get("message"), "导入失败");
                } catch (Exception e) {
                    sr.error = e.toString();
                }
                s.results.add(sr);
                if (sr.success) s.successCount++;
                else s.failCount++;
                s.completed++;
            }
            s.status = "COMPLETED";
        } catch (Exception e) {
            s.status = "FAILED";
            s.currentSource = "ERROR: " + e;
        } finally {
            s.endTime = System.currentTimeMillis();
        }
    }
}
