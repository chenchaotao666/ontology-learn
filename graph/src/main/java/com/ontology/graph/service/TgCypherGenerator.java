package com.ontology.graph.service;

import com.ontology.graph.model.dto.RenderQueryRequest;
import com.ontology.graph.query.QueryParser;

import lombok.Getter;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

@Component
public class TgCypherGenerator {
    @Getter
    public static class Translation {
        public List<String> statements = new ArrayList<>();
        public String cypher;
        public Map<String, Object> params = new LinkedHashMap<>();
    }

    public static String esc(String s) {
        if (s == null || s.isBlank()) throw new IllegalArgumentException("空标识符");
        return s.matches("[a-zA-Z_][a-zA-Z_0-9]*") ? s : "`" + s.replace("`", "``") + "`";
    }

    public static String label(String name) {
        return name == null || name.isBlank() ? "" : ":" + esc(name);
    }

    private String props(Map<String, Object> values, Translation t) {
        StringJoiner j = new StringJoiner(", ", " {", "}");
        if (values == null || values.isEmpty()) return "";
        values.forEach(
                (k, v) -> {
                    String key = "p" + t.params.size();
                    t.params.put(key, v);
                    j.add(esc(k) + ": $" + key);
                });
        return j.toString();
    }

    public Translation translate(RenderQueryRequest req) {
        var start = req.getStartNode();
        if (start == null) throw new IllegalArgumentException("startNode 不能为空");
        var t = new Translation();
        String root = "(n" + label(start.getLabel()) + props(start.getFilters(), t) + ")";
        String where = "";
        if (start.getId() != null && !start.getId().isBlank()) {
            t.params.put("id", Long.parseLong(start.getId()));
            where = " WHERE id(n) = $id";
        }
        int limit = QueryParser.clamp(req.getLimit(), 100, 500);
        t.statements.add("MATCH " + root + where + " RETURN n LIMIT " + limit);
        for (var exp : req.getExpansions()) {
            String dir = QueryParser.first(exp.getDirection(), "BOTH").toUpperCase(Locale.ROOT);
            if (!Set.of("IN", "OUT", "BOTH").contains(dir)) throw new IllegalArgumentException(dir);
            int min = exp.getMinDepth() == null ? 1 : exp.getMinDepth(),
                    max = exp.getMaxDepth() == null ? 1 : exp.getMaxDepth();
            if (min < 1 || max < min || max > 10) throw new IllegalArgumentException("扩展深度范围 1-10");
            if (req.getMaxDepth() != null) max = Math.min(req.getMaxDepth(), max);
            if (max < min) continue;
            String edge =
                    (dir.equals("IN") ? "<-" : "-")
                            + "[r"
                            + label(exp.getEdgeType())
                            + (max > 1 ? "*" + min + ".." + max : "")
                            + props(exp.getEdgeFilters(), t)
                            + "]"
                            + (dir.equals("OUT") ? "->" : "-");
            t.statements.add(
                    "MATCH p="
                            + root
                            + edge
                            + "(m"
                            + label(exp.getTargetLabel())
                            + ")"
                            + where
                            + " RETURN p LIMIT "
                            + limit);
        }
        t.cypher = String.join(";\n", t.statements);
        return t;
    }
}
