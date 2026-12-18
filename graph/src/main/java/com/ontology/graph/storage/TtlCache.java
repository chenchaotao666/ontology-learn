package com.ontology.graph.storage;

import lombok.RequiredArgsConstructor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@RequiredArgsConstructor
public class TtlCache<K, V> {
    private final long ttlMs;

    private record Entry<V>(V value, long ts) {}

    private final Map<K, Entry<V>> store = new ConcurrentHashMap<>();

    public V get(K key) {
        if (key == null) return null;
        var entry = store.get(key);
        if (entry == null) return null;
        if (System.currentTimeMillis() - entry.ts >= ttlMs) {
            store.remove(key, entry);
            return null;
        }
        return entry.value;
    }

    public void put(K key, V value) {
        if (key != null && value != null && ttlMs > 0)
            store.put(key, new Entry<>(value, System.currentTimeMillis()));
    }

    public V getOrLoad(K key, Supplier<V> loader) {
        if (key == null || loader == null) return null;
        if (ttlMs <= 0) return loader.get();
        var e =
                store.compute(
                        key,
                        (k, last) -> {
                            if (last != null && System.currentTimeMillis() - last.ts < ttlMs)
                                return last;
                            V v = loader.get();
                            return v == null ? null : new Entry<>(v, System.currentTimeMillis());
                        });
        return e == null ? null : e.value;
    }

    public void clear() {
        store.clear();
    }

    public void invalidate(K key) {
        store.remove(key);
    }

    public int size() {
        return store.size();
    }
}
