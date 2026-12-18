package com.ontology.graph.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ontology.graph.model.entity.OntologyClass;
import com.ontology.graph.model.entity.OntologyProperty;
import com.ontology.graph.storage.JsonFileStore;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OntologyService {
    private static final String FILE = "ontology.json";
    private final JsonFileStore store;

    @jakarta.annotation.PostConstruct
    public void seedIfEmpty() {
        if (!list().isEmpty()) return;
        var person = seed("seed-person", "Person", "person");
        person.getProperties().add(prop("p-name", "name", "name", "name", "STRING", true));
        person.getProperties()
                .add(
                        prop(
                                "p-full",
                                "fullName",
                                "person.firstName + ' ' + person.lastName",
                                "full_name",
                                "STRING",
                                false));
        person.getProperties().add(prop("p-age", "age", "person.age", "age", "INT", false));
        person.getProperties()
                .add(
                        prop(
                                "p-city",
                                "city",
                                "coalesce(person.address.city,'未知')",
                                "city",
                                "STRING",
                                false));
        var company = seed("seed-company", "Company", "company");
        company.getProperties().add(prop("c-name", "name", "name", "name", "STRING", true));
        company.getProperties()
                .add(prop("c-hq", "hqCity", "company.hqCity", "hq_city", "STRING", false));
        var worksAt = seed("seed-worksat", "WorksAt", "works_at");
        worksAt.setTgType("EDGE");
        worksAt.setDescription("就职关系本体，映射为 TuGraph works_at 边");
        worksAt.setSourceClassId("seed-person");
        worksAt.setTargetClassId("seed-company");
        worksAt.setSourceRefField("personId");
        worksAt.setTargetRefField("companyId");
        worksAt.getProperties()
                .add(prop("w-p", "personId", "personId", "personId", "STRING", true));
        worksAt.getProperties()
                .add(prop("w-c", "companyId", "companyId", "companyId", "STRING", true));
        worksAt.getProperties()
                .add(prop("w-s", "sinceYear", "sinceYear", "since_year", "INT", false));
        store.write(FILE, List.of(person, company, worksAt));
    }

    private OntologyClass seed(String id, String name, String label) {
        var c = new OntologyClass();
        c.setId(id);
        c.setName(name);
        c.setTgLabel(label);
        c.setCreateTime(System.currentTimeMillis());
        prepare(c);
        return c;
    }

    private OntologyProperty prop(
            String id, String name, String expr, String tg, String type, boolean pk) {
        var p = new OntologyProperty();
        p.setId(id);
        p.setName(name);
        p.setExpression(expr);
        p.setTgProperty(tg);
        p.setDataType(type);
        p.setPrimaryKey(pk);
        p.setRequired(pk);
        return p;
    }

    public OntologyClass getById(String id) {
        return list().stream().filter(o -> Objects.equals(o.getId(), id)).findFirst().orElse(null);
    }

    public List<OntologyClass> list() {
        return store.read(FILE, new TypeReference<>() {}, new ArrayList<>());
    }

    public OntologyClass get(String id) {
        return list().stream()
                .filter(o -> Objects.equals(id, o.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("本体类不存在 " + id));
    }

    private String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private void prepare(OntologyClass c) {
        c.setUpdateTime(System.currentTimeMillis());
        if (c.getProperties() == null) c.setProperties(new ArrayList<>());
        for (var p : c.getProperties()) if (p.getId() == null) p.setId(uuid());
    }

    public synchronized OntologyClass create(OntologyClass c) {
        var l = list();
        if (c.getId() == null) c.setId(uuid());
        if (l.stream().anyMatch(o -> o.getId().equals(c.getId())))
            throw new IllegalArgumentException(c.getId());
        c.setCreateTime(System.currentTimeMillis());
        prepare(c);
        l.add(c);
        store.write(FILE, l);
        return c;
    }

    public synchronized OntologyClass update(String id, OntologyClass c) {
        var l = list();
        for (int i = 0; i < l.size(); i++)
            if (id.equals(l.get(i).getId())) {
                c.setId(id);
                c.setCreateTime(l.get(i).getCreateTime());
                prepare(c);
                l.set(i, c);
                store.write(FILE, l);
                return c;
            }
        throw new IllegalArgumentException(id);
    }

    public synchronized boolean delete(String id) {
        var l = list();
        if (!l.removeIf(o -> id.equals(o.getId()))) throw new IllegalArgumentException(id);
        store.write(FILE, l);
        return true;
    }
}
