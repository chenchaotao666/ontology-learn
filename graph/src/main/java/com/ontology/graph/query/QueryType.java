package com.ontology.graph.query;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum QueryType {
    DIRECT_RELATIONS("direct-relations", 1),
    SUBGRAPH("subgraph", 2),
    PATH("path", 3),
    NEIGHBORS("neighbors", 1);
    private final String code;
    private final int defaultDepth;

    public String code() {
        return code;
    }

    public int defaultDepth() {
        return defaultDepth;
    }

    public static QueryType from(String name) {
        if (name == null) return null;
        for (var t : values())
            if (t.code.equalsIgnoreCase(name.trim()) || t.name().equalsIgnoreCase(name.trim()))
                return t;
        return null;
    }
}
