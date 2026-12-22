package io.grimorio.userservice.exception;

public class InvalidUserStateException extends RuntimeException {

    public InvalidUserStateException() {
        super("Stored user data is incomplete");
    }
}
