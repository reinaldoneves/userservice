package io.getarrays.userservice.filter;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.getarrays.userservice.exception.ApiErrorResponse;
import io.getarrays.userservice.exception.InvalidUserStateException;
import io.getarrays.userservice.exception.MissingCredentialsException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.dao.DataAccessException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;
import static org.springframework.util.StringUtils.hasText;

@Slf4j
public class CustomAuthenticationFilter extends UsernamePasswordAuthenticationFilter {

    private final AuthenticationManager authenticationManager;
    private final ObjectMapper objectMapper;

    public CustomAuthenticationFilter(
            AuthenticationManager authenticationManager,
            ObjectMapper objectMapper) {
        this.authenticationManager = authenticationManager;
        this.objectMapper = objectMapper;
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request, HttpServletResponse response) throws AuthenticationException {
        String username = request.getParameter("username");
        String password = request.getParameter("password");
        log.debug("Starting authentication attempt");
        if (!hasText(username) || !hasText(password)) {
            throw new MissingCredentialsException();
        }
        UsernamePasswordAuthenticationToken authenticationToken
                = new UsernamePasswordAuthenticationToken(username, password);
        log.debug("Authenticating credentials with AuthenticationManager");
        try {
            return authenticationManager.authenticate(authenticationToken);
        } catch (DataAccessException | InvalidUserStateException exception) {
            log.error("Authentication data could not be loaded", exception);
            throw new AuthenticationServiceException(
                    "Authentication service is temporarily unavailable", exception);
        }

    }

    @Override
    protected void successfulAuthentication(HttpServletRequest request, HttpServletResponse response, FilterChain chain, Authentication authentication) throws IOException, ServletException {
        User user = (User) authentication.getPrincipal();
        try {
            // WARNING: Don't do this in a production environment. Encrypt secret instead.
            Algorithm algorithm = Algorithm.HMAC256("secret".getBytes());

            String accessToken = JWT.create()
                    .withSubject(user.getUsername())
                    .withExpiresAt(new Date(System.currentTimeMillis() + 10 * 60 * 1000))
                    .withIssuer(request.getRequestURL().toString())
                    .withClaim("roles", user.getAuthorities().stream()
                            .map(authority -> authority.getAuthority())
                            .collect(Collectors.toList()))
                    .sign(algorithm);

            String refreshToken = JWT.create()
                    .withSubject(user.getUsername())
                    .withExpiresAt(new Date(System.currentTimeMillis() + 10 * 60 * 1000))
                    .withIssuer(request.getRequestURL().toString())
                    .sign(algorithm);

            Map<String, String> tokens = new HashMap<>();
            tokens.put("access_token", accessToken);
            tokens.put("refresh_token", refreshToken);
            response.setContentType(APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), tokens);
            log.info("Authentication succeeded and tokens were returned");
        } catch (JWTCreationException exception) {
            log.error("Token generation failed", exception);
            writeError(
                    response,
                    request.getRequestURI(),
                    INTERNAL_SERVER_ERROR.value(),
                    "TOKEN_GENERATION_FAILED",
                    "Authentication tokens could not be generated");
        }

    }

    @Override
    protected void unsuccessfulAuthentication(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException failed) throws IOException, ServletException {
        boolean missingCredentials = failed instanceof MissingCredentialsException;
        boolean authenticationUnavailable = failed instanceof AuthenticationServiceException;
        int status = missingCredentials ? BAD_REQUEST.value()
                : authenticationUnavailable ? SERVICE_UNAVAILABLE.value()
                : UNAUTHORIZED.value();
        String code = missingCredentials ? "MISSING_CREDENTIALS"
                : authenticationUnavailable ? "AUTHENTICATION_SERVICE_UNAVAILABLE"
                : "INVALID_CREDENTIALS";
        String message = missingCredentials ? "Username and password are required"
                : authenticationUnavailable ? "Authentication service is temporarily unavailable"
                : "Username or password is incorrect";
        log.info("Authentication failed ({})", code);
        writeError(response, request.getRequestURI(), status, code, message);
    }

    private void writeError(
            HttpServletResponse response, String path, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                Instant.now(),
                status,
                status == INTERNAL_SERVER_ERROR.value() ? "Internal Server Error"
                        : status == BAD_REQUEST.value() ? "Bad Request"
                        : status == SERVICE_UNAVAILABLE.value() ? "Service Unavailable"
                        : "Unauthorized",
                code,
                message,
                path));
    }
}

