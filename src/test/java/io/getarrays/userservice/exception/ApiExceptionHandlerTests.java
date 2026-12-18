package io.getarrays.userservice.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiExceptionHandlerTests {

    private final ApiExceptionHandler exceptionHandler = new ApiExceptionHandler();

    @Test
    void mapsMissingUserToNotFoundResponse() {
        HttpServletRequest request = request("/api/users/missing");

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleUserNotFound(
                new UserNotFoundException("missing"), request);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        ApiErrorResponse body = Objects.requireNonNull(response.getBody(), "Expected an error response body");
        assertEquals("USER_NOT_FOUND", body.code());
    }

    @Test
    void mapsUnexpectedErrorsToGenericInternalServerError() {
        HttpServletRequest request = request("/api/users");

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleUnexpected(
                new IllegalStateException("internal detail"), request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiErrorResponse body = Objects.requireNonNull(response.getBody(), "Expected an error response body");
        assertEquals("INTERNAL_SERVER_ERROR", body.code());
        assertEquals("An unexpected error occurred", body.message());
    }

    private HttpServletRequest request(String requestUri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(requestUri);
        return request;
    }
}
