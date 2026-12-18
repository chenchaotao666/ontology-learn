package com.dteontometadataservice.ontology.service;

import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class SpiderCsvReader {
    public List<String> extractDdlStatements(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null) return out;
        List<List<String>> rows = parseCsv(csv);
        for (int i = 0; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.isEmpty()) continue;
            if (i == 0 && row.get(0).trim().equalsIgnoreCase("table_name")) continue;
            String ddl = row.size() > 1 ? row.get(1) : row.get(0);
            if (ddl != null && !ddl.isBlank()) out.add(ddl.trim());
        }
        return out;
    }

    public List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else inQuotes = false;
                } else field.append(c);
            } else if (c == '"') inQuotes = true;
            else if (c == ',' || c == '\n') {
                cur.add(field.toString());
                field.setLength(0);
                if (c == '\n') {
                    rows.add(cur);
                    cur = new ArrayList<>();
                }
            } else if (c != '\r') field.append(c);
        }
        if (field.length() > 0 || !cur.isEmpty()) {
            cur.add(field.toString());
            rows.add(cur);
        }
        return rows;
    }
}
