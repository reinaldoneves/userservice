package io.getarrays.userservice.exception;

import org.springframework.security.core.AuthenticationException;

public class MissingCredentialsException extends AuthenticationException {

    public MissingCredentialsException() {
        super("Username and password are required");
    }
}
