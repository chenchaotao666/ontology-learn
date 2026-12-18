package com.ontology.graph.expression;

import java.math.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

public final class FieldExpressionEvaluator {
    public static Object evaluate(String expression, Map<String, Object> row) {
        if (expression == null || expression.isBlank()) return null;
        try {
            var p = new Parser(expression, row);
            Object v = p.expr();
            if (!p.peek().isEmpty()) throw new IllegalArgumentException(p.peek());
            return v;
        } catch (RuntimeException e) {
            return "ERROR: " + e.getMessage();
        }
    }

    private record Interval(long n, ChronoUnit unit) {}

    private static BigDecimal num(Object x) {
        return x == null ? BigDecimal.ZERO : new BigDecimal(x.toString());
    }

    private static boolean truth(Object x) {
        return x instanceof Number ? num(x).signum() != 0 : Boolean.parseBoolean(String.valueOf(x));
    }

    private static LocalDateTime date(Object x) {
        if (x instanceof LocalDateTime dt) return dt;
        if (x instanceof Number n) {
            long t = n.longValue();
            return LocalDateTime.ofInstant(
                    Math.abs(t) < 100000000000L
                            ? Instant.ofEpochSecond(t)
                            : Instant.ofEpochMilli(t),
                    ZoneId.systemDefault());
        }
        String s = x.toString().replace(' ', 'T');
        return s.length() == 10 ? LocalDate.parse(s).atStartOfDay() : LocalDateTime.parse(s);
    }

    private static ChronoUnit unit(Object x) {
        return ChronoUnit.valueOf(
                x.toString().toUpperCase(Locale.ROOT).replaceFirst("S$", "") + "S");
    }

    private static Object shift(Object x, Object y, int sign) {
        Interval i =
                y instanceof Interval v ? v : new Interval(num(y).longValue(), ChronoUnit.DAYS);
        return date(x).plus(i.n * sign, i.unit);
    }

    private static class Parser {
        static final Pattern TOKEN =
                Pattern.compile(
                        "'(?:''|[^'])*'|\"[^\"]*\"|`[^`]*`|\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?|[\\p{L}_$][\\p{L}\\d_.$]*|<=|>=|<>|!=|\\S");
        List<String> tokens = new ArrayList<>();
        int pos;
        Map<String, Object> row;

        Parser(String s, Map<String, Object> row) {
            this.row = row;
            TOKEN.matcher(s).results().forEach(m -> tokens.add(m.group()));
        }

        String peek() {
            return pos < tokens.size() ? tokens.get(pos) : "";
        }

        String next() {
            return tokens.get(pos++);
        }

        boolean eat(String s) {
            if (!peek().equalsIgnoreCase(s)) return false;
            pos++;
            return true;
        }

        void need(String s) {
            if (!eat(s)) throw new IllegalArgumentException("Expected " + s);
        }

        Object expr() {
            Object v = and();
            while (eat("OR")) v = truth(v) | truth(and());
            return v;
        }

        Object and() {
            Object v = cmp();
            while (eat("AND")) v = truth(v) & truth(cmp());
            return v;
        }

        Object cmp() {
            if (eat("NOT")) return !truth(cmp());
            Object a = sum();
            if (eat("IS")) {
                boolean neg = eat("NOT");
                need("NULL");
                return (a == null) != neg;
            }
            if (!peek().matches("=|!=|<>|<|>|<=|>=")) return a;
            String op = next();
            Object b = sum();
            if (a == null || b == null) return false;
            int c =
                    a instanceof Number && b instanceof Number
                            ? num(a).compareTo(num(b))
                            : a.toString().compareTo(b.toString());
            return switch (op) {
                case "=" -> c == 0;
                case ">" -> c > 0;
                case "<" -> c < 0;
                case ">=" -> c >= 0;
                case "<=" -> c <= 0;
                default -> c != 0;
            };
        }

        Object sum() {
            Object a = product();
            while (peek().matches("[+-]")) {
                boolean plus = next().equals("+");
                Object b = product();
                if (b instanceof Interval) a = shift(a, b, plus ? 1 : -1);
                else if (plus && (a instanceof String || b instanceof String))
                    a = String.valueOf(a) + b;
                else a = plus ? num(a).add(num(b)) : num(a).subtract(num(b));
            }
            return a;
        }

        Object product() {
            Object a = atom();
            while (peek().matches("[*/%]")) {
                String op = next();
                var b = num(atom());
                a =
                        op.equals("*")
                                ? num(a).multiply(b)
                                : b.signum() == 0
                                        ? BigDecimal.ZERO
                                        : op.equals("%")
                                                ? num(a).remainder(b)
                                                : num(a).divide(b, 6, RoundingMode.HALF_UP);
            }
            return a;
        }

        Object atom() {
            if (eat("(")) {
                Object v = expr();
                need(")");
                return v;
            }
            if (eat("-")) return num(atom()).negate();
            if (eat("+") || eat("DISTINCT")) return atom();
            if (eat("NULL")) return null;
            if (eat("TRUE") || eat("*")) return true;
            if (eat("FALSE")) return false;
            if (eat("CASE")) {
                boolean simple = !peek().equalsIgnoreCase("WHEN");
                Object subject = simple ? expr() : null;
                boolean found = false;
                Object out = null;
                while (eat("WHEN")) {
                    Object cond = expr();
                    need("THEN");
                    Object val = expr();
                    if (!found && (simple ? Objects.equals(subject, cond) : truth(cond))) {
                        found = true;
                        out = val;
                    }
                }
                if (eat("ELSE")) {
                    Object alt = expr();
                    if (!found) out = alt;
                }
                need("END");
                return out;
            }
            if (eat("INTERVAL")) return new Interval(num(atom()).longValue(), unit(next()));
            String s = next();
            if (s.startsWith("'")) return s.substring(1, s.length() - 1).replace("''", "'");
            if (Character.isDigit(s.charAt(0))) return num(s);
            if (!eat("(")) {
                String k = s.replace("\"", "").replace("\u0060", "");
                return row.getOrDefault(k, row.get(k.substring(k.lastIndexOf('.') + 1)));
            }
            String f = s.toUpperCase(Locale.ROOT);
            List<Object> args = new ArrayList<>();
            if (f.equals("CAST")) {
                Object x = expr();
                need("AS");
                String type = next().toUpperCase(Locale.ROOT);
                if (eat("(")) {
                    while (!eat(")")) next();
                }
                need(")");
                return x == null
                        ? null
                        : type.matches("INT.*|BIGINT|LONG|DOUBLE|DECIMAL|NUMBER|FLOAT")
                                ? num(x)
                                : x.toString();
            }
            if (f.equals("EXTRACT")) {
                String part = next();
                need("FROM");
                var dt = date(expr());
                need(")");
                return switch (part.toUpperCase(Locale.ROOT)) {
                    case "YEAR" -> dt.getYear();
                    case "MONTH" -> dt.getMonthValue();
                    case "DAY" -> dt.getDayOfMonth();
                    case "HOUR" -> dt.getHour();
                    case "MINUTE" -> dt.getMinute();
                    default -> dt.getSecond();
                };
            }
            if (!eat(")")) {
                do {
                    args.add(expr());
                } while (eat(","));
                need(")");
            }
            if (f.startsWith("PERCENTILE_") && eat("WITHIN")) {
                need("GROUP");
                need("(");
                need("ORDER");
                need("BY");
                Object x = expr();
                eat("ASC");
                eat("DESC");
                need(")");
                return x;
            }
            return call(f, args);
        }

        Object call(String f, List<Object> a) {
            Object x = a.isEmpty() ? null : a.get(0), y = a.size() > 1 ? a.get(1) : null;
            String s = Objects.toString(x, "");
            return switch (f) {
                case "UPPER" -> s.toUpperCase(Locale.ROOT);
                case "LOWER" -> s.toLowerCase(Locale.ROOT);
                case "TRIM" -> s.trim();
                case "LENGTH" -> s.length();
                case "CONCAT" ->
                        a.stream().map(v -> Objects.toString(v, "")).reduce("", String::concat);
                case "SUBSTRING", "SUBSTR" -> {
                    int i = Math.max(0, Math.min(s.length(), num(y).intValue() - 1));
                    yield s.substring(
                            i,
                            a.size() > 2
                                    ? Math.min(s.length(), i + num(a.get(2)).intValue())
                                    : s.length());
                }
                case "REPLACE" -> s.replace(y.toString(), a.get(2).toString());
                case "IFNULL", "COALESCE" ->
                        a.stream().filter(Objects::nonNull).findFirst().orElse(null);
                case "IF" -> truth(x) ? y : a.get(2);
                case "ABS" -> num(x).abs();
                case "ROUND" -> num(x).setScale(num(y).intValue(), RoundingMode.HALF_UP);
                case "COUNT" -> x == null ? 0 : 1;
                case "VARIANCE", "STDDEV", "STDDEV_POP" -> 0;
                case "NOW" -> LocalDateTime.now();
                case "DATEDIFF" ->
                        ChronoUnit.DAYS.between(date(y).toLocalDate(), date(x).toLocalDate());
                case "DATE_ADD", "DATE_SUB" -> shift(x, y, f.equals("DATE_ADD") ? 1 : -1);
                case "DATE_FORMAT" ->
                        date(x).format(
                                        DateTimeFormatter.ofPattern(
                                                y.toString()
                                                        .replace("%Y", "yyyy")
                                                        .replace("%m", "MM")
                                                        .replace("%d", "dd")
                                                        .replace("%H", "HH")
                                                        .replace("%i", "mm")
                                                        .replace("%s", "ss")));
                case "DATE_TRUNC" ->
                        switch (unit(x)) {
                            case YEARS -> date(y).withDayOfYear(1).toLocalDate().atStartOfDay();
                            case MONTHS -> date(y).withDayOfMonth(1).toLocalDate().atStartOfDay();
                            default -> date(y).truncatedTo(unit(x));
                        };
                case "FROM_UNIXTIME" -> date(num(x));
                case "UNIX_TIMESTAMP" ->
                        (x == null ? LocalDateTime.now() : date(x))
                                .atZone(ZoneId.systemDefault())
                                .toEpochSecond();
                default -> x;
            };
        }
    }
}
