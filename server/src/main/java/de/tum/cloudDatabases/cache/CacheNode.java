package de.tum.cloudDatabases.cache;

import java.time.LocalDateTime;

public class CacheNode<S, T> {
    private S key;
    private int numAccesses;
    private int counter;
    private LocalDateTime lastUsed;
    private T value;

    public CacheNode(S key, int counter, LocalDateTime lastUsed, T value) {
        this.key = key;
        this.numAccesses = 0;
        this.counter = counter;
        this.lastUsed = lastUsed;
        this.value = value;
    }

    public S getKey() {
        return key;
    }

    public void setKey(S key) {
        this.key = key;
    }

    public int getNumAccesses() {
        return numAccesses;
    }

    public void setNumAccesses(int numAccesses) {
        this.numAccesses = numAccesses;
    }

    public int getCounter() {
        return counter;
    }

    public void setCounter(int counter) {
        this.counter = counter;
    }

    public LocalDateTime getLastUsed() {
        return lastUsed;
    }

    public void setLastUsed(LocalDateTime lastUsed) {
        this.lastUsed = lastUsed;
    }

    public T getValue() {
        return value;
    }

    public void setValue(T value) {
        this.value = value;
    }

    @Override
    public boolean equals(Object o) {

        if (o == this) {
            return true;
        }

        if (!(o instanceof CacheNode<?, ?> c)) {
            return false;
        }

        return key.equals(c.key) && value.equals(c.value);
    }
}
