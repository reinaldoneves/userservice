package io.getarrays.userservice.filter;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.getarrays.userservice.exception.ApiErrorResponse;
import io.getarrays.userservice.exception.InvalidAccessTokenException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;

import static java.util.Arrays.stream;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@Slf4j
public class CustomAuthorizationFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;

    public CustomAuthorizationFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        log.debug("Authorizing {} {}", request.getMethod(), request.getRequestURI());

        String contextPath = request.getContextPath();
        String requestUri = request.getRequestURI();
        if (requestUri.equals(contextPath + "/api/login")
                || requestUri.equals(contextPath + "/api/token/refresh")) {
            log.debug("Skipping access-token authentication for login or refresh endpoint");
            filterChain.doFilter(request, response);
            return;
        } else {
            String authorizationHeader = request.getHeader(AUTHORIZATION);
            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                UsernamePasswordAuthenticationToken authenticationToken;
                try {
                    String token = authorizationHeader.substring("Bearer ".length());
                    authenticationToken = buildAuthenticationFromToken(token);
                } catch (InvalidAccessTokenException exception) {
                    log.info("Access token rejected");
                    response.setStatus(UNAUTHORIZED.value());
                    response.setContentType(APPLICATION_JSON_VALUE);
                    objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                            Instant.now(),
                            UNAUTHORIZED.value(),
                            UNAUTHORIZED.getReasonPhrase(),
                            "INVALID_ACCESS_TOKEN",
                            exception.getMessage(),
                            request.getRequestURI()));
                    return;
                }
                SecurityContextHolder.getContext().setAuthentication(authenticationToken);
                log.debug("Bearer token validated; authentication established with {} authorities",
                        authenticationToken.getAuthorities().size());
                filterChain.doFilter(request, response);
            } else {
                log.debug("No bearer token found; continuing without authentication");
                filterChain.doFilter(request, response);
            }
        }
    }

    private UsernamePasswordAuthenticationToken buildAuthenticationFromToken(String token) {
        Algorithm algorithm = Algorithm.HMAC256("secret".getBytes());
        JWTVerifier verifier = JWT.require(algorithm).build();
        DecodedJWT decodedJWT;
        String[] roles;
        try {
            decodedJWT = verifier.verify(token);
            roles = decodedJWT.getClaim("roles").asArray(String.class);
        } catch (JWTVerificationException exception) {
            throw new InvalidAccessTokenException();
        }

        String username = decodedJWT.getSubject();
        if (username == null || username.isBlank() || roles == null
                || stream(roles).anyMatch(role -> role == null || role.isBlank())) {
            throw new InvalidAccessTokenException();
        }

        Collection<SimpleGrantedAuthority> authorities = new ArrayList<>();
        stream(roles).forEach(role -> authorities.add(new SimpleGrantedAuthority(role)));
        return new UsernamePasswordAuthenticationToken(username, null, authorities);
    }
}
