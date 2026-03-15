package de.tum.cloudDatabases;

import java.io.Serializable;

/**
 * Represents a key-value pair.
 *
 * @param <K> the type of the key
 * @param <V> the type of the value
 */
public class KVObject<K,V> implements Serializable {
    private final K key;
    private final V value;

    public KVObject(K key, V value) {
        this.key = key;
        this.value = value;
    }

    public K getKey() {
        return key;
    }

    public V getValue() {
        return value;
    }
}
