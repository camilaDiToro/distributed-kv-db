package de.tum.cloudDatabases.exceptions;

public class HashRingException extends RuntimeException {
    public HashRingException(String message) {
        super(message);
    }

    public HashRingException(String message, Throwable cause) {
        super(message, cause);
    }
}
