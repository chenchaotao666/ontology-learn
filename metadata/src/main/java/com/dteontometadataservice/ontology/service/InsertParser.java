package com.dteontometadataservice.ontology.service;

import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Service;

@Service
public class InsertParser {
    public static class TableSamples {
        public String table;
        public final LinkedHashSet<String> columnOrder = new LinkedHashSet<>();
        public final Map<String, LinkedHashSet<String>> columnValues = new LinkedHashMap<>();
        public final Map<String, List<String>> columnRawValues = new LinkedHashMap<>();
        public final Map<String, Integer> columnNullCount = new LinkedHashMap<>();
        public final Map<String, Integer> columnSeenCount = new LinkedHashMap<>();
        public int rowCount;
    }

    private static final int MAX_DISTINCT_PER_COL = 200;
    private static final int RAW_CAP = 1000;
    private static final Pattern HEAD = Pattern.compile(
        "(?i)insert\\s+(?:ignore\\s+)?into\\s+([^\\s(]+)\\s*(?:\\(([^)]*)\\))?\\s*values\\s*");

    public Map<String, TableSamples> parse(String script) {
        Map<String, TableSamples> out = new LinkedHashMap<>();
        if (script == null || script.isBlank()) return out;
        String text = DdlParser.stripComments(script);
        Matcher m = HEAD.matcher(text);
        while (m.find()) {
            String table = NameNormalizer.unquoteDotted(m.group(1));
            table = table.substring(table.lastIndexOf('.') + 1);
            TableSamples ts = out.computeIfAbsent(table, k -> new TableSamples());
            ts.table = table;
            List<String> cols = m.group(2) == null ? List.of()
                : Arrays.stream(m.group(2).split(",")).map(NameNormalizer::unquote).toList();
            ts.columnOrder.addAll(cols);
            int pos = m.end();
            while (pos < text.length() && text.charAt(pos) == '(') {
                int close = DdlParser.matchParen(text, pos);
                if (close < 0) break;
                List<String> vals = DdlParser.splitTopLevel(text.substring(pos + 1, close));
                ts.rowCount++;
                for (int i = 0; i < vals.size() && (cols.isEmpty() || i < cols.size()); i++) {
                    String col = cols.isEmpty() ? "__pos_" + (i + 1) : cols.get(i);
                    ts.columnOrder.add(col);
                    putValue(ts, col, vals.get(i));
                }
                pos = close + 1;
                while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
                if (pos >= text.length() || text.charAt(pos) != ',') break;
                pos++;
                while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
            }
            m.region(pos, text.length());
        }
        return out;
    }

    private void putValue(TableSamples ts, String col, String raw) {
        ts.columnSeenCount.merge(col, 1, Integer::sum);
        if (raw.equalsIgnoreCase("NULL")) {
            ts.columnNullCount.merge(col, 1, Integer::sum);
            return;
        }
        String norm = raw;
        if (raw.length() >= 2 && (raw.startsWith("'") || raw.startsWith("\"")))
            norm = raw.substring(1, raw.length() - 1).replace("''", "'").replace("\"\"", "\"");
        Set<String> set = ts.columnValues.computeIfAbsent(col, k -> new LinkedHashSet<>());
        if (set.size() < MAX_DISTINCT_PER_COL) set.add(norm);
        List<String> rv = ts.columnRawValues.computeIfAbsent(col, k -> new ArrayList<>());
        if (rv.size() < RAW_CAP) rv.add(norm);
    }
}
