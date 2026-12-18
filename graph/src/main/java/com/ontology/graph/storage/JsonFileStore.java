package com.ontology.graph.storage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.*;

@Component
@RequiredArgsConstructor
public class JsonFileStore {
    private final File dataDir;
    private final ObjectMapper mapper;

    public File file(String filename) {
        return new File(dataDir, filename);
    }

    public synchronized <T> T read(String filename, TypeReference<T> type, T fallback) {
        File f = file(filename);
        if (!f.exists()) return fallback;
        try {
            String json = Files.readString(f.toPath());
            return json.isBlank() ? fallback : mapper.readValue(json, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public synchronized void write(String filename, Object value) {
        try {
            Path dest = file(filename).toPath(), tmp = dest.resolveSibling(filename + ".tmp");
            Files.write(tmp, mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value));
            Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
