package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import org.springframework.stereotype.Service;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;


@Service
public class FileIngestService {
    private static final String ALLOWED_ROOT = "/opt/technical";
    private final BaselineExtractor extractor;
    private final SpiderCsvReader csvReader;

    public FileIngestService(BaselineExtractor extractor, SpiderCsvReader csvReader) {
        this.extractor = extractor;
        this.csvReader = csvReader;
    }

    public List<BatchSource> ingestFromPath(String name, String rawPath, boolean optimize) throws Exception {
        Path requested = Path.of(rawPath).toRealPath();
        Path root = Path.of(ALLOWED_ROOT).toRealPath();
        if (!requested.startsWith(root)) throw new IllegalArgumentException("仅允许读取 " + ALLOWED_ROOT + " 下的路径");
        List<Path> files = new ArrayList<>();
        if (Files.isRegularFile(requested)) files.add(requested);
        else try (var stream = Files.walk(requested)) {
            stream.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().equalsIgnoreCase("DDL.csv"))
                .sorted().forEach(files::add);
        }
        List<BatchSource> items = new ArrayList<>();
        for (Path f : files) {
            String source = f.getParent().getFileName().toString();
            String rel = Files.isDirectory(requested) ? requested.relativize(f).toString() : f.getFileName().toString();
            try {
                Path real = f.toRealPath();
                if (!real.startsWith(root)) throw new IllegalArgumentException("超出允许目录");
                String ddl = String.join("\n", csvReader.extractDdlStatements(Files.readString(real)));
                items.add(new BatchSource(source, rel, extractor.extract(name, ddl, "DDL", optimize, source, rel), null));
            } catch (Exception e) {
                items.add(new BatchSource(source, rel, null, e.toString()));
            }
        }
        return items;
    }

    public BatchSource ingestUploaded(String name, String fileName, byte[] bytes, boolean optimize) {
        String source = Path.of(Objects.toString(fileName, "uploaded")).getFileName().toString();
        boolean csv = source.toLowerCase().endsWith(".csv");
        if (csv) source = source.substring(0, source.length() - 4);
        try {
            String content = new String(bytes, StandardCharsets.UTF_8);
            String text = csv ? String.join("\n", csvReader.extractDdlStatements(content)) : content;
            return new BatchSource(source, fileName, extractor.extract(name, text, "AUTO", optimize, source, fileName), null);
        } catch (Exception e) {
            return new BatchSource(source, fileName, null, e.toString());
        }
    }
}
