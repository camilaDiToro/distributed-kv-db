package de.tum.cloudDatabases.exceptions;

public class KVServerException extends RuntimeException{
    public KVServerException(String message) {
        super(message);
    }

    public KVServerException(String message, Throwable cause) {
        super(message, cause);
    }
}
