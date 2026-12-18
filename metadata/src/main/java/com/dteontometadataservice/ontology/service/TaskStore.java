package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentHashMap;


@Service
public class TaskStore {
    public static class Task {
        public String id;
        public String ontologyName;
        public String ddl;
        public LocalDateTime createTime;
        public String status;
        public OntologyResult result;
        public String error;
    }

    private final Map<String, Task> tasks = new ConcurrentHashMap<>();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public Task create(String ontologyName, String ddl) {
        Task t = new Task();
        t.id = "T" + System.currentTimeMillis() + new Random().nextInt(100, 999);
        t.ontologyName = ontologyName;
        t.ddl = ddl;
        t.createTime = LocalDateTime.now();
        t.status = "SUCCESS";
        tasks.put(t.id, t);
        return t;
    }

    public void fail(Task t, String err) {
        t.status = "FAILED";
        t.error = err;
    }

    public Optional<Task> get(String id) {
        return Optional.ofNullable(tasks.get(id));
    }

    public List<Task> list() {
        List<Task> l = new ArrayList<>(tasks.values());
        l.sort(Comparator.comparing((Task x) -> x.createTime).reversed());
        return l;
    }

    public boolean delete(String id) {
        return tasks.remove(id) != null;
    }

    public String fmtTime(LocalDateTime t) {
        return t == null ? "" : t.format(FMT);
    }
}
