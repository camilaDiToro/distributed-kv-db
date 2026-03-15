package de.tum.cloudDatabases.exceptions;

public class WrongArgumentsCountException extends EchoClientException{
    public WrongArgumentsCountException(String message) {
        super(message);
    }
}
