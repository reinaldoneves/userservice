package io.getarrays.userservice.exception;

public class TokenGenerationException extends RuntimeException {

    public TokenGenerationException(Throwable cause) {
        super("Could not generate authentication tokens", cause);
    }
}
