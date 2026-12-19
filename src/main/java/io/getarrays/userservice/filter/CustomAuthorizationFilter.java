package io.getarrays.userservice.filter;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import io.getarrays.userservice.exception.ApiErrorResponse;
import io.getarrays.userservice.exception.InvalidAccessTokenException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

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
    private final Algorithm jwtAlgorithm;
    private final RequestMatcher publicEndpoints;
    private final RequestMatcher mappedControllers;

    public CustomAuthorizationFilter(
            ObjectMapper objectMapper,
            Algorithm jwtAlgorithm,
            RequestMatcher publicEndpoints,
            RequestMatcher mappedControllers) {
        this.objectMapper = objectMapper;
        this.jwtAlgorithm = jwtAlgorithm;
        this.publicEndpoints = publicEndpoints;
        this.mappedControllers = mappedControllers;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (publicEndpoints.matches(request)) {
            return true;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.equals("/actuator")
                && !path.startsWith("/actuator/")
                && !mappedControllers.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        log.debug("Authorizing {} {}", request.getMethod(), request.getRequestURI());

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
        } else {
            log.debug("No bearer token found; continuing without authentication");
        }
        filterChain.doFilter(request, response);
    }

    private UsernamePasswordAuthenticationToken buildAuthenticationFromToken(String token) {
        JWTVerifier verifier = JWT.require(jwtAlgorithm).build();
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
