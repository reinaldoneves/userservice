package io.grimorio.userservice.security;

import com.auth0.jwt.algorithms.Algorithm;
import io.grimorio.userservice.filter.CustomAuthenticationFilter;
import io.grimorio.userservice.filter.CustomAuthorizationFilter;
import io.grimorio.userservice.service.JwtTokenService;
import io.grimorio.userservice.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

@Configuration
@EnableWebSecurity
@Slf4j
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthenticationManager authenticationManager,
            ApiSecurityExceptionHandler securityExceptionHandler,
            ObjectMapper objectMapper,
            Algorithm jwtAlgorithm,
            JwtTokenService jwtTokenService,
            UserService userService,
            RequestMappingHandlerMapping requestMappingHandlerMapping) throws Exception {
        log.info("Configuring security filter chain");
        RequestMatcher publicEndpoints = publicEndpointMatcher();
        RequestMatcher mappedControllers = mappedControllerMatcher(requestMappingHandlerMapping);
        CustomAuthenticationFilter customAuthenticationFilter =
                new CustomAuthenticationFilter(
                        authenticationManager, objectMapper, jwtTokenService, userService);

        customAuthenticationFilter.setFilterProcessesUrl("/api/login");
        log.debug("Authentication filter configured for POST /api/login");

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(publicEndpoints).permitAll()
                        .requestMatchers(GET, "/api/sample").authenticated()
                        .requestMatchers(GET, "/api/users")
                        .hasAnyAuthority("ROLE_USER", "ROLE_SUPER_ADMIN")
                        .requestMatchers(PATCH, "/api/user/*").hasAuthority("ROLE_SUPER_ADMIN")
                        .requestMatchers(POST, "/api/user/save")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_SUPER_ADMIN")
                        .requestMatchers(GET, "/api/token/configurations/*")
                        .hasAuthority("ROLE_ADMIN")
                        .requestMatchers(PUT, "/api/token/configurations/*")
                        .hasAuthority("ROLE_ADMIN")
                        .requestMatchers(POST, "/api/token/debug")
                        .hasAuthority("ROLE_SUPER_ADMIN")
                        .requestMatchers(POST, "/api/role/save", "/api/form/addtouser")
                        .hasAuthority("ROLE_SUPER_ADMIN")
                        .requestMatchers("/actuator/**").authenticated()
                        .requestMatchers(mappedControllers).authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(securityExceptionHandler)
                        .accessDeniedHandler(securityExceptionHandler))
                .authenticationManager(authenticationManager);
        http.addFilter(customAuthenticationFilter);
        http.addFilterBefore(
                new CustomAuthorizationFilter(
                        objectMapper, jwtAlgorithm, publicEndpoints, mappedControllers),
                UsernamePasswordAuthenticationFilter.class);
        SecurityFilterChain securityFilterChain = http.build();
        log.info("Security filter chain configured");
        return securityFilterChain;
    }

    @Bean
    Algorithm jwtAlgorithm(@Value("${app.security.jwt.secret}") String secret) {
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < 32) {
            throw new IllegalStateException("JWT secret must be at least 32 bytes long");
        }
        return Algorithm.HMAC256(key);
    }

    private RequestMatcher publicEndpointMatcher() {
        return request -> {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            return path.equals("/swagger-ui.html")
                    || path.startsWith("/swagger-ui/")
                    || path.equals("/v3/api-docs")
                    || path.startsWith("/v3/api-docs/")
                    || path.equals("/openapi.yaml")
                    || path.equals("/api/login")
                    || path.equals("/api/token/refresh");
        };
    }

    private RequestMatcher mappedControllerMatcher(
            RequestMappingHandlerMapping requestMappingHandlerMapping) {
        return request -> {
            try {
                return requestMappingHandlerMapping.getHandler(request) != null;
            } catch (Exception exception) {
                throw new IllegalStateException(
                        "Could not resolve the MVC handler for authorization", exception);
            }
        };
    }

    @Bean
    AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration) throws Exception {
        log.debug("Resolving AuthenticationManager");
        return authenticationConfiguration.getAuthenticationManager();
    }

}
