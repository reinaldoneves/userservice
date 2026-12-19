package io.getarrays.userservice.exception;

public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Refresh token is invalid or expired");
    }

    public InvalidRefreshTokenException(Throwable cause) {
        super("Refresh token is invalid or expired", cause);
    }
}
