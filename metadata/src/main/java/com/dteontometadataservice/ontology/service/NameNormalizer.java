package com.dteontometadataservice.ontology.service;

import java.util.List;
import java.util.StringJoiner;

public final class NameNormalizer {
    private NameNormalizer() {}

    private static final List<String> LAYER_PREFIXES = List.of("staging_", "dimension_", "fact_", "fct_",
        "ods_", "stg_", "dim_", "dwd_", "dws_", "ads_", "app_", "mid_");
    private static final List<String> FACT_PREFIXES = List.of("fact_", "fct_", "dwd_", "dws_");
    private static final List<String> DIM_PREFIXES = List.of("dim_", "dimension_");
    private static final List<String> COL_SUFFIXES = List.of("_sk", "_flg", "_ts");

    public static String unquoteDotted(String ident) {
        if (ident == null) return "";
        StringJoiner result = new StringJoiner(".");
        for (String s : ident.trim().split("\\.")) result.add(unquote(s));
        return result.toString();
    }

    public static String unquote(String ident) {
        if (ident == null) return "";
        String s = ident.trim();
        if (s.length() >= 2) {
            char a = s.charAt(0), b = s.charAt(s.length() - 1);
            if ((a == b && (a == 96 || a == '"' || a == '\'')) || (a == '[' && b == ']'))
                s = s.substring(1, s.length() - 1);
        }
        return s.trim().toLowerCase();
    }

    public static String layerOf(String n) {
        for (String p : LAYER_PREFIXES) if (n.startsWith(p)) return p.substring(0, p.length() - 1);
        return "raw";
    }

    public static boolean isFact(String n) {
        return FACT_PREFIXES.stream().anyMatch(n::startsWith);
    }

    public static boolean isDimension(String n) {
        return DIM_PREFIXES.stream().anyMatch(n::startsWith);
    }

    public static boolean isEventLog(String n) {
        return n.startsWith("event_") || n.endsWith("_log") || n.startsWith("log_")
            || n.contains("_event") || n.startsWith("audit_");
    }

    public static String normalizeTable(String n) {
        for (String p : LAYER_PREFIXES) if (n.startsWith(p)) return n.substring(p.length());
        return n;
    }

    public static String normalizeColumn(String n) {
        for (String s : COL_SUFFIXES)
            if (n.endsWith(s) && n.length() > s.length()) return n.substring(0, n.length() - s.length());
        return n;
    }

    public static String titleCase(String snakeName) {
        if (snakeName == null || snakeName.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String p : snakeName.split("[_\\s]+")) {
            if (!p.isEmpty()) sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(' ');
        }
        return sb.toString().trim();
    }
}
