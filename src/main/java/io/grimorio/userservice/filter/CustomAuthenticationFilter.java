package io.grimorio.userservice.filter;

import com.auth0.jwt.exceptions.JWTCreationException;
import io.grimorio.userservice.exception.ApiErrorResponse;
import io.grimorio.userservice.exception.InvalidUserStateException;
import io.grimorio.userservice.exception.MissingCredentialsException;
import io.grimorio.userservice.service.JwtTokenService;
import io.grimorio.userservice.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.dao.DataAccessException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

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
    private final JwtTokenService jwtTokenService;
    private final UserService userService;

    public CustomAuthenticationFilter(
            AuthenticationManager authenticationManager,
            ObjectMapper objectMapper,
            JwtTokenService jwtTokenService,
            UserService userService) {
        this.authenticationManager = authenticationManager;
        this.objectMapper = objectMapper;
        this.jwtTokenService = jwtTokenService;
        this.userService = userService;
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
        org.springframework.security.core.userdetails.User principal =
                (org.springframework.security.core.userdetails.User) authentication.getPrincipal();
        try {
            io.grimorio.userservice.domain.User user = userService.getUser(principal.getUsername());
            String issuer = request.getRequestURL().toString();
            String accessToken = jwtTokenService.createAccessToken(
                    user,
                    principal.getAuthorities().stream()
                            .map(authority -> authority.getAuthority())
                            .filter(authority -> !authority.startsWith("FACTOR_"))
                            .toList(),
                    issuer);
            String refreshToken = jwtTokenService.createRefreshToken(user.getUsername(), issuer);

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

