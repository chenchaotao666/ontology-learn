package com.ontology.graph.service;

import org.springframework.expression.*;

import java.util.Map;

public class MapPropertyAccessor implements PropertyAccessor {
    public Class<?>[] getSpecificTargetClasses() {
        return new Class[] {Map.class};
    }

    public boolean canRead(EvaluationContext c, Object target, String name) {
        return target instanceof Map;
    }

    public TypedValue read(EvaluationContext c, Object target, String name) {
        return new TypedValue(((Map<?, ?>) target).get(name));
    }

    public boolean canWrite(EvaluationContext c, Object target, String name) {
        return false;
    }

    public void write(EvaluationContext c, Object target, String name, Object value)
            throws AccessException {
        throw new AccessException("只读");
    }
}
