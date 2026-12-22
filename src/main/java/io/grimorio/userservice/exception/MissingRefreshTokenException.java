package io.grimorio.userservice.exception;

public class MissingRefreshTokenException extends RuntimeException {

    public MissingRefreshTokenException() {
        super("Refresh token is required");
    }
}
