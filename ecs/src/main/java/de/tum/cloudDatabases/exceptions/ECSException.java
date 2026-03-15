package de.tum.cloudDatabases.exceptions;

public class ECSException extends RuntimeException {
    public ECSException(String message) {
        super(message);
    }

    public ECSException(String message, Throwable cause) {
        super(message, cause);
    }
}
