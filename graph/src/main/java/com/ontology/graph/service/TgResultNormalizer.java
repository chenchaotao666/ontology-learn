package com.ontology.graph.service;

import com.ontology.graph.model.dto.RenderQueryResult;
import com.ontology.graph.model.dto.RenderQueryResult.TgEdge;
import com.ontology.graph.model.dto.RenderQueryResult.TgNode;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Component
public class TgResultNormalizer {
    @SuppressWarnings("unchecked")
    public void normalizeRow(
            List<?> row, RenderQueryResult result, boolean nodeProps, boolean edgeProps) {
        if (row == null) return;
        for (Object cell : row) {
            if (cell instanceof List<?> list) {
                normalizeRow(list, result, nodeProps, edgeProps);
                continue;
            }
            if (!(cell instanceof Map<?, ?> m)) continue;
            String id = Objects.toString(m.get("identity"), Objects.toString(m.get("id"), null)),
                    label = Objects.toString(m.get("label"), "");
            Map<String, Object> props =
                    m.get("properties") instanceof Map
                            ? (Map<String, Object>) m.get("properties")
                            : flatProperties(m);
            if (m.containsKey("src") && m.containsKey("dst")) {
                var edge = new TgEdge();
                edge.setSource(String.valueOf(m.get("src")));
                edge.setTarget(String.valueOf(m.get("dst")));
                edge.setLabel(label);
                edge.setId(
                        id == null ? edge.getSource() + ":" + label + ":" + edge.getTarget() : id);
                edge.setDirection(Boolean.FALSE.equals(m.get("forward")) ? "IN" : "OUT");
                if (edgeProps) edge.setProperties(props);
                if (result.getEdges().stream()
                        .noneMatch(e -> Objects.equals(e.getId(), edge.getId())))
                    result.getEdges().add(edge);
            } else if (id != null || m.containsKey("label")) {
                var n = new TgNode();
                n.setId(id);
                n.setGraph(result.getGraph());
                n.setLabel(label);
                if (nodeProps) n.setProperties(props);
                if (id == null
                        || result.getNodes().stream()
                                .noneMatch(o -> id.equals(o.getId()) && label.equals(o.getLabel())))
                    result.getNodes().add(n);
            }
        }
    }

    private Map<String, Object> flatProperties(Map<?, ?> raw) {
        var props = new LinkedHashMap<String, Object>();
        var metadata =
                Set.of(
                        "id",
                        "identity",
                        "label",
                        "type",
                        "src",
                        "dst",
                        "source",
                        "target",
                        "forward",
                        "properties");
        raw.forEach(
                (key, value) -> {
                    if (key instanceof String s && !metadata.contains(s)) props.put(s, value);
                });
        return props;
    }
}
