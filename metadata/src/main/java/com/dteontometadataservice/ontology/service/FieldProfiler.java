package com.dteontometadataservice.ontology.service;

import com.dteontometadataservice.ontology.model.*;
import java.util.*;
import java.util.regex.*;
import org.springframework.stereotype.Service;
/** 01:25–01:29，格式、单位和敏感字段规则仅恢复可辨认部分。 */

@Service
public class FieldProfiler {
    private static final Map<String, String> FORMATS = Map.of(
        "email", "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", "cn_mobile", "1[3-9]\\d{9}",
        "cn_idcard", "\\d{17}[0-9Xx]", "bankcard", "\\d{16,19}");

    public void profile(FieldModel f, RawColumn c, InsertParser.TableSamples ts) {
        String n = (String) f.properties.get("raw_column");
        List<String> vals = ts == null ? List.of() : ts.columnRawValues.getOrDefault(n, List.of());
        Set<String> set = new HashSet<>();
        for (String v : vals) set.add(v.trim().toLowerCase());
        for (List<String> pair : List.of(List.of("0","1"), List.of("N","Y"), List.of("F","T"),
                List.of("false","true"), List.of("no","yes"))) {
            if (set.size() == 2 && pair.stream().allMatch(v -> set.contains(v.toLowerCase()))) {
                f.enum_values = new ArrayList<>(pair);
                if (!f.constraints.contains("ENUM")) f.constraints.add("ENUM");
                f.properties.put("is_boolean", true);
            }
        }
        if (!set.isEmpty() && set.size() <= 2 && n.matches("(is_|has_).*|.*_(flg|flag|bool)"))
            f.properties.put("is_boolean", true);
        if (f.properties.containsKey("is_boolean")) f.tags.add("boolean");
        for (var e : FORMATS.entrySet()) {
            if (!set.isEmpty() && set.stream().allMatch(v -> v.matches(e.getValue()))) {
                f.properties.put("format", e.getKey());
                f.properties.put("format_pattern", e.getValue());
                break;
            }
        }
        if (n.matches(".*_(date|dt|ts|time|at)") || f.data_type.matches("DATE|TIME|TIMESTAMP")) {
            String grain = f.data_type.equals("DATE") ? "DAY" : "SECOND";
            if (!set.isEmpty() && set.stream().allMatch(v -> v.matches("\\d{4}"))) grain = "YEAR";
            if (!set.isEmpty() && set.stream().allMatch(v -> v.matches("\\d{4}[-/]\\d{1,2}"))) grain = "MONTH";
            f.properties.put("time_granularity", grain);
        }
        if (n.matches(".*_(amt|amount|price|cost|balance)")) f.properties.put("unit", "currency");
        else if (n.matches(".*_(rate|pct|ratio)")) f.properties.put("unit", "percent");
        else if (n.matches(".*_(qty|count|cnt|num)")) f.properties.put("unit", "count");
        String level = n.matches(".*(password|passwd|secret|_pwd|_token).*") ? "CREDENTIAL"
            : n.matches(".*(idcard|identity|passport|phone|mobile|email|bankcard|account_no).*")
                || f.properties.containsKey("format") ? "DIRECT_IDENTIFIER"
            : n.matches(".*(address|_addr|location|postal|birth|gender).*") ? "QUASI_IDENTIFIER" : null;
        if (level != null) {
            f.properties.put("sensitivity", level);
            f.tags.add(level.equals("CREDENTIAL") ? "sensitive" : "pii");
        }
        if (ts == null || !ts.columnSeenCount.containsKey(n)) return;
        int seen = ts.columnSeenCount.get(n), nulls = ts.columnNullCount.getOrDefault(n, 0);
        f.properties.put("null_rate", round3((double) nulls / seen));
        f.properties.put("fill_rate", round3((double) (seen - nulls) / seen));
        List<Double> nums = new ArrayList<>();
        Map<String,Integer> freq = new LinkedHashMap<>();
        for (String v : vals) {
            freq.merge(v, 1, Integer::sum);
            try { nums.add(Double.parseDouble(v)); } catch (NumberFormatException ignored) {}
        }
        if (!nums.isEmpty()) {
            Collections.sort(nums);
            f.properties.put("numeric_mean", round3(nums.stream().mapToDouble(Double::doubleValue).average().orElseThrow()));
            f.properties.put("numeric_median", round3(nums.get(nums.size()/2)));
            f.properties.put("numeric_min", nums.get(0));
            f.properties.put("numeric_max", nums.get(nums.size()-1));
        }
        if (!freq.isEmpty()) f.properties.put("most_frequent", Collections.max(freq.entrySet(), Map.Entry.comparingByValue()).getKey());
    }

    private double round3(double x) {
        return Math.round(x * 1000) / 1000.0;
    }
}
