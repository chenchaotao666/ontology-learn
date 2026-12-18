package com.ontology.graph.service;

import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

@Component
public class ExpressionEvaluator {
    private final SpelExpressionParser parser = new SpelExpressionParser();

    private String normalize(String s) {
        return s.trim().replaceAll("(?<![#\\w])coalesce\\(", "#coalesce(");
    }

    public static Object coalesce(Object... values) {
        return Arrays.stream(values).filter(Objects::nonNull).findFirst().orElse(null);
    }

    public Object evaluate(String expression, Map<String, Object> root) {
        if (expression == null || expression.isBlank()) return null;
        try {
            var ctx =
                    SimpleEvaluationContext.forPropertyAccessors(new MapPropertyAccessor())
                            .withRootObject(root)
                            .build();
            ctx.setVariable(
                    "coalesce", ExpressionEvaluator.class.getMethod("coalesce", Object[].class));
            return parser.parseExpression(normalize(expression)).getValue(ctx);
        } catch (Exception e) {
            throw new IllegalArgumentException("表达式求值失败 " + expression, e);
        }
    }

    public boolean isParseable(String expression) {
        try {
            if (expression != null && !expression.isBlank())
                parser.parseExpression(normalize(expression));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
