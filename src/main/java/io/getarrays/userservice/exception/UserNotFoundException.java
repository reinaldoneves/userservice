package io.getarrays.userservice.exception;

import org.springframework.security.core.userdetails.UsernameNotFoundException;

public class UserNotFoundException extends UsernameNotFoundException {

    public UserNotFoundException(String username) {
        super("User not found: " + username);
    }
}
