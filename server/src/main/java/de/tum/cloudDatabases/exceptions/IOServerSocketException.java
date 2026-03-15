package de.tum.cloudDatabases.exceptions;

public class IOServerSocketException extends RuntimeException{
    public IOServerSocketException(String message) {
        super(message);
    }

    public IOServerSocketException(String message, Throwable cause) {
        super(message, cause);
    }
}
