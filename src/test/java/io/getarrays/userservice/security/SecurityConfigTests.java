package io.getarrays.userservice.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecurityConfigTests {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void rejectsJwtSecretsShorterThan32Bytes() {
        assertThrows(IllegalStateException.class, () -> securityConfig.jwtAlgorithm("short"));
    }

    @Test
    void acceptsJwtSecretsAtLeast32BytesLong() {
        assertDoesNotThrow(() ->
                securityConfig.jwtAlgorithm("test-only-jwt-secret-not-for-production-1234567890"));
    }
}
