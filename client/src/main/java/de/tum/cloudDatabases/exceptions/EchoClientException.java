package de.tum.cloudDatabases.exceptions;

public class EchoClientException extends RuntimeException{

    public EchoClientException() {
    }

    public EchoClientException(String message) {
        super(message);
    }

    public EchoClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
