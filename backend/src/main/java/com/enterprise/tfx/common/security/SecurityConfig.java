package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.ApiErrorCode;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final ProblemDetailFactory problemDetailFactory;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<JwtTokenVerifier> jwtTokenVerifierProvider;
    private final ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider;

    public SecurityConfig(
            ProblemDetailFactory problemDetailFactory,
            ObjectMapper objectMapper,
            ObjectProvider<JwtTokenVerifier> jwtTokenVerifierProvider,
            ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider
    ) {
        this.problemDetailFactory = problemDetailFactory;
        this.objectMapper = objectMapper;
        this.jwtTokenVerifierProvider = jwtTokenVerifierProvider;
        this.sessionStatusCheckerProvider = sessionStatusCheckerProvider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BR-AUTH-01: BCrypt cost >= 12
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public UserDetailsService disabledDefaultUserDetailsService() {
        // Prevents Spring Boot UserDetailsServiceAutoConfiguration from creating a default in-memory user/password.
        return username -> {
            throw new UsernameNotFoundException("Built-in JWT authentication does not use default UserDetailsService.");
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${tfx.security.cors.allowed-origins:http://localhost:5173}") String allowedOriginsCsv
    ) {
        List<String> allowedOrigins = Arrays.stream(allowedOriginsCsv.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "Idempotency-Key",
                "traceparent",
                "tracestate"
        ));
        configuration.setExposedHeaders(List.of("X-Trace-Id", "Idempotency-Replayed", "Location"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // CSRF disabled for stateless JSON bearer API; /api/v1/auth/refresh enforces SameSite=Strict cookie + Origin check.
        http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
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

        JwtTokenVerifier verifier = jwtTokenVerifierProvider.getIfAvailable();
        if (verifier != null) {
            JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(
                    verifier,
                    sessionStatusCheckerProvider,
                    problemDetailFactory,
                    objectMapper
            );
            http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        }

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
