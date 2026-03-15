package de.tum.cloudDatabases;

import java.io.IOException;

public interface KVWriter<K,V> {
    public void write(K key, V value) throws IOException;
}
