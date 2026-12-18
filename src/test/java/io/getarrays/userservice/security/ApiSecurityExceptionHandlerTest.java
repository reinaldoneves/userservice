package io.getarrays.userservice.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiSecurityExceptionHandlerTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final ApiSecurityExceptionHandler handler =
            new ApiSecurityExceptionHandler(objectMapper);

    @Test
    void unauthenticatedRequestReturnsStructuredUnauthorizedError() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.commence(
                request,
                response,
                new InsufficientAuthenticationException("Authentication required"));

        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertEquals(401, response.getStatus());
        assertEquals("AUTHENTICATION_REQUIRED", body.get("code").asText());
        assertEquals("/api/users", body.get("path").asText());
    }

    @Test
    void forbiddenRequestReturnsStructuredAccessDeniedError() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("Role required"));

        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertEquals(403, response.getStatus());
        assertEquals("ACCESS_DENIED", body.get("code").asText());
        assertEquals("/api/users", body.get("path").asText());
    }
}
