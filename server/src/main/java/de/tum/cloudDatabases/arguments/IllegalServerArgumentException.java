package de.tum.cloudDatabases.arguments;

import de.tum.cloudDatabases.exceptions.KVServerException;

public class IllegalServerArgumentException extends KVServerException {
    public IllegalServerArgumentException(String message) {
        super(message);
    }

    public IllegalServerArgumentException(String message, Throwable cause) {
        super(message, cause);
    }
}
