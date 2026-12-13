package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.ApiErrorCode;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final ProblemDetailFactory problemDetailFactory;
    private final ObjectMapper objectMapper;

    public SecurityConfig(ProblemDetailFactory problemDetailFactory, ObjectMapper objectMapper) {
        this.problemDetailFactory = problemDetailFactory;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // CSRF disabled for stateless JSON bearer API; refresh cookie endpoint enforces SameSite=Strict + Origin checks in Phase 1.
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeProblem(
                                        request,
                                        response,
                                        HttpStatus.UNAUTHORIZED,
                                        ApiErrorCode.AUTH_INVALID_CREDENTIALS,
                                        "Authentication is required to access this resource."
                                )
                        )
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeProblem(
                                        request,
                                        response,
                                        HttpStatus.FORBIDDEN,
                                        ApiErrorCode.FORBIDDEN_ACCESS,
                                        "You do not have permission to perform this action."
                                )
                        )
                );
        return http.build();
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            ApiErrorCode errorCode,
            String detail
    ) throws IOException {
        ProblemDetail problem = problemDetailFactory.create(status, errorCode, detail, request, List.of());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
