package de.tum.cloudDatabases.exceptions;

public class ECSCommandException extends RuntimeException{
    public ECSCommandException(String message) {
        super(message);
    }

    public ECSCommandException(String message, Throwable cause) {
        super(message, cause);
    }
}
