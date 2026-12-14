package com.enterprise.tfx.auth.infrastructure;

import com.enterprise.tfx.common.security.PublicEndpoint;
import com.enterprise.tfx.common.security.PublicEndpoints;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Auth-owned security wiring: BCrypt encoder (BR-AUTH-01) and unauthenticated auth endpoints.
 */
@Configuration
public class AuthSecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BR-AUTH-01: BCrypt cost >= 12
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public PublicEndpoints authPublicEndpoints() {
        return new PublicEndpoints(List.of(
                new PublicEndpoint(HttpMethod.POST, "/api/v1/auth/login"),
                new PublicEndpoint(HttpMethod.POST, "/api/v1/auth/refresh")
        ));
    }
}
