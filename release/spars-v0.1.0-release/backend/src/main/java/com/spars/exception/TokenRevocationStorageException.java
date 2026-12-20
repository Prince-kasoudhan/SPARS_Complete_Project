package com.spars.exception;

public class TokenRevocationStorageException extends RuntimeException {

    public TokenRevocationStorageException(String message) {
        super(message);
    }

    public TokenRevocationStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
