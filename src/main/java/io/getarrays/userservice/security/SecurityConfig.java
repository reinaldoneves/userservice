package io.getarrays.userservice.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.getarrays.userservice.filter.CustomAuthenticationFilter;
import io.getarrays.userservice.filter.CustomAuthorizationFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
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
            ObjectMapper objectMapper) throws Exception {
        log.info("Configuring security filter chain");
        CustomAuthenticationFilter customAuthenticationFilter =
                new CustomAuthenticationFilter(authenticationManager, objectMapper);

        customAuthenticationFilter.setFilterProcessesUrl("/api/login");
        log.debug("Authentication filter configured for POST /api/login");

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/openapi.yaml").permitAll()
                        .requestMatchers("/api/login/**", "/api/token/refresh/**").permitAll()
                        .requestMatchers(GET, "/api/sample").authenticated()
                        .requestMatchers(GET, "/api/users")
                        .hasAnyAuthority("ROLE_USER", "ROLE_SUPER_ADMIN")
                        .requestMatchers(GET, "/api/user/**")
                        .hasAnyAuthority("ROLE_USER", "ROLE_SUPER_ADMIN")
                        .requestMatchers(PATCH, "/api/user/**").hasAuthority("ROLE_SUPER_ADMIN")
                        .requestMatchers(POST, "/api/user/save/**")
                        .hasAnyAuthority("ROLE_ADMIN", "ROLE_SUPER_ADMIN")
                        .requestMatchers(POST, "/api/role/save/**", "/api/form/addtouser/**")
                        .hasAuthority("ROLE_SUPER_ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(securityExceptionHandler)
                        .accessDeniedHandler(securityExceptionHandler))
                .authenticationManager(authenticationManager);
        http.addFilter(customAuthenticationFilter);
        http.addFilterBefore(
                new CustomAuthorizationFilter(objectMapper),
                UsernamePasswordAuthenticationFilter.class);
        SecurityFilterChain securityFilterChain = http.build();
        log.info("Security filter chain configured");
        return securityFilterChain;
    }

    @Bean
    AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration) throws Exception {
        log.debug("Resolving AuthenticationManager");
        return authenticationConfiguration.getAuthenticationManager();
    }

}
