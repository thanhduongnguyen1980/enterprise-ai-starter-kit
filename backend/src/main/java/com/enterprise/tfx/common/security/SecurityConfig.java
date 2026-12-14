package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.ErrorCode;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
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
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final List<PublicEndpoint> PLATFORM_PUBLIC_ENDPOINTS = List.of(
            new PublicEndpoint(HttpMethod.GET, "/actuator/health/liveness"),
            new PublicEndpoint(HttpMethod.GET, "/actuator/health/readiness")
    );

    private final ProblemDetailFactory problemDetailFactory;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<JwtTokenVerifier> jwtTokenVerifierProvider;
    private final ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider;
    private final List<PublicEndpoints> modulePublicEndpoints;
    private final List<PasswordChangeAllowedEndpoints> modulePasswordChangeAllowedEndpoints;

    public SecurityConfig(
            ProblemDetailFactory problemDetailFactory,
            ObjectMapper objectMapper,
            ObjectProvider<JwtTokenVerifier> jwtTokenVerifierProvider,
            ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider,
            List<PublicEndpoints> modulePublicEndpoints,
            List<PasswordChangeAllowedEndpoints> modulePasswordChangeAllowedEndpoints
    ) {
        this.problemDetailFactory = problemDetailFactory;
        this.objectMapper = objectMapper;
        this.jwtTokenVerifierProvider = jwtTokenVerifierProvider;
        this.sessionStatusCheckerProvider = sessionStatusCheckerProvider;
        this.modulePublicEndpoints = modulePublicEndpoints == null ? List.of() : List.copyOf(modulePublicEndpoints);
        this.modulePasswordChangeAllowedEndpoints = modulePasswordChangeAllowedEndpoints == null
                ? List.of()
                : List.copyOf(modulePasswordChangeAllowedEndpoints);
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
        List<PublicEndpoint> publicEndpoints = resolvePublicEndpoints();

        // CSRF disabled for stateless JSON bearer API; refresh cookies enforce SameSite=Strict + Origin verification.
        http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    for (PublicEndpoint endpoint : publicEndpoints) {
                        auth.requestMatchers(endpoint.method(), endpoint.path()).permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeProblem(
                                        request,
                                        response,
                                        HttpStatus.UNAUTHORIZED,
                                        CommonErrorCode.AUTH_INVALID_CREDENTIALS,
                                        "Authentication is required to access this resource."
                                )
                        )
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeProblem(
                                        request,
                                        response,
                                        HttpStatus.FORBIDDEN,
                                        CommonErrorCode.FORBIDDEN_ACCESS,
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
                    objectMapper,
                    publicEndpoints,
                    resolvePasswordChangeAllowedEndpoints()
            );
            http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        }

        return http.build();
    }

    private List<PublicEndpoint> resolvePublicEndpoints() {
        List<PublicEndpoint> resolved = new ArrayList<>(PLATFORM_PUBLIC_ENDPOINTS);
        for (PublicEndpoints group : modulePublicEndpoints) {
            resolved.addAll(group.endpoints());
        }
        return List.copyOf(resolved);
    }

    private List<PublicEndpoint> resolvePasswordChangeAllowedEndpoints() {
        List<PublicEndpoint> resolved = new ArrayList<>();
        for (PasswordChangeAllowedEndpoints group : modulePasswordChangeAllowedEndpoints) {
            resolved.addAll(group.endpoints());
        }
        return List.copyOf(resolved);
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            ErrorCode errorCode,
            String detail
    ) throws IOException {
        ProblemDetail problem = problemDetailFactory.create(status, errorCode, detail, request, List.of());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
