package io.grimorio.userservice.exception;

public class DuplicateUserException extends RuntimeException {

    public DuplicateUserException() {
        super("A user with this username already exists");
    }
}
