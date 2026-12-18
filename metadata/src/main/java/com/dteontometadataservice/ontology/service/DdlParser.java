package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Service;

@Service
public class DdlParser {
    private static final Pattern CREATE_PATTERN = Pattern.compile(
        "(?i)create\\s+(?:temporary\\s+)?table\\s+(?:if\\s+not\\s+exists\\s+)?([^\\s(]+)\\s*\\(");
    private static final Pattern COMMENT = Pattern.compile("(?i)comment\\s*=?\\s*'((?:''|[^'])*)'");
    private static final Pattern REF = Pattern.compile("(?i)references\\s+([^\\s(]+)\\s*\\(([^)]+)\\)");

    public List<RawTable> parse(String ddl) {
        List<RawTable> tables = new ArrayList<>();
        if (ddl == null || ddl.isBlank()) return tables;
        String text = stripComments(ddl);
        Matcher m = CREATE_PATTERN.matcher(text);
        while (m.find()) {
            int open = m.end() - 1, close = matchParen(text, open);
            if (close < 0) continue;
            RawTable t = new RawTable();
            String full = NameNormalizer.unquoteDotted(m.group(1));
            int dot = full.lastIndexOf('.');
            t.schema = dot < 0 ? "" : full.substring(0, dot);
            t.rawTableName = full.substring(dot + 1);
            int end = text.indexOf(';', close);
            Matcher tc = COMMENT.matcher(text.substring(close + 1, end < 0 ? text.length() : end));
            if (tc.find()) t.tableComment = tc.group(1).replace("''", "'");
            parseBody(t, text.substring(open + 1, close));
            tables.add(t);
            m.region(close + 1, text.length());
        }
        return tables;
    }

    private void parseBody(RawTable table, String body) {
        for (String item : splitTopLevel(body)) {
            String lower = item.toLowerCase().replaceFirst("^constraint\\s+\\S+\\s+", "");
            if (lower.startsWith("primary key")) {
                table.primaryKeys.addAll(parenList(item));
                table.pkDeclared = true;
            } else if (lower.startsWith("unique")) {
                table.uniqueKeys.add(parenList(item));
            } else if (lower.startsWith("foreign key")) {
                addForeignKey(table, item, parenList(item));
            } else if (!lower.matches("(?s)^(key|index|check|partition|constraint)\\b.*")) {
                RawColumn c = parseColumn(item);
                if (c == null) continue;
                table.columns.add(c);
                if (c.inlinePrimaryKey) {
                    table.primaryKeys.add(c.rawColumnName);
                    table.pkDeclared = true;
                }
                if (c.inlineUnique) table.uniqueKeys.add(List.of(c.rawColumnName));
                if (c.inlineRefTable != null) addForeignKey(table, item, List.of(c.rawColumnName));
            }
        }
    }

    private RawColumn parseColumn(String item) {
        Matcher name = Pattern.compile("(?s)^(\\S+)(?:\\s+(.*))?$").matcher(item);
        if (!name.find()) return null;
        RawColumn c = new RawColumn(NameNormalizer.unquote(name.group(1)));
        String rest = Objects.toString(name.group(2), "");
        Matcher type = Pattern.compile("^([a-zA-Z0-9_]+)\\s*(\\([\\d,\\s]+\\))?").matcher(rest);
        c.rawDataType = c.baseType = "UNKNOWN";
        if (type.find()) {
            c.baseType = type.group(1).toUpperCase();
            c.rawDataType = c.baseType + Objects.toString(type.group(2), "").replaceAll("\\s+", "");
            rest = rest.substring(type.end());
        }
        String lower = rest.toLowerCase();
        c.notNull = lower.contains("not null");
        c.inlinePrimaryKey = lower.contains("primary key");
        c.inlineUnique = lower.contains("unique");
        Matcher def = Pattern.compile("(?i)default\\s+('(?:''|[^'])*'|\\S+)").matcher(rest);
        if (def.find()) c.defaultValue = def.group(1).replace("''", "'");
        Matcher cm = COMMENT.matcher(rest);
        if (cm.find()) c.comment = cm.group(1).replace("''", "'");
        Matcher ref = REF.matcher(rest);
        if (ref.find()) {
            c.inlineRefTable = NameNormalizer.unquoteDotted(ref.group(1));
            c.inlineRefColumn = NameNormalizer.unquote(ref.group(2).split(",")[0]);
        }
        return c;
    }

    private void addForeignKey(RawTable t, String item, List<String> cols) {
        Matcher ref = REF.matcher(item);
        if (!ref.find()) return;
        RawForeignKey fk = new RawForeignKey();
        fk.fromTable = t.rawTableName;
        fk.fromColumns = cols;
        fk.toTable = NameNormalizer.unquoteDotted(ref.group(1));
        fk.toColumns = splitCsv(ref.group(2));
        t.foreignKeys.add(fk);
    }

    private List<String> parenList(String item) {
        int i = item.indexOf('('), j = item.indexOf(')', i);
        return i < 0 || j < 0 ? List.of() : splitCsv(item.substring(i + 1, j));
    }

    private List<String> splitCsv(String text) {
        return Arrays.stream(text.split(",")).map(NameNormalizer::unquote).toList();
    }

    static String stripComments(String sql) {
        return Pattern.compile("(?s)'(?:''|[^'])*'|\"(?:\"\"|[^\"])*\"|--[^\\r\\n]*|/\\*.*?\\*/")
            .matcher(sql).replaceAll(m -> m.group().startsWith("-") || m.group().startsWith("/")
                ? " " : Matcher.quoteReplacement(m.group()));
    }

    static int matchParen(String s, int open) {
        return scan(s, open + 1, null);
    }

    static List<String> splitTopLevel(String s) {
        List<String> items = new ArrayList<>();
        scan(s, 0, items);
        return items;
    }

    // 合并视频里 DDL 与 INSERT 的括号、引号和顶层逗号扫描逻辑。
    private static int scan(String s, int start, List<String> items) {
        int depth = 0;
        char quote = 0;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote && i + 1 < s.length() && s.charAt(i + 1) == quote) i++;
                else if (c == quote) quote = 0;
            } else if (c == '\'' || c == '"' || c == 96) quote = c;
            else if (c == '(') depth++;
            else if (c == ')' && --depth < 0) return i;
            else if (items != null && depth == 0 && c == ',') {
                items.add(s.substring(start, i).trim());
                start = i + 1;
            }
        }
        if (items != null && start < s.length()) items.add(s.substring(start).trim());
        return -1;
    }
}
