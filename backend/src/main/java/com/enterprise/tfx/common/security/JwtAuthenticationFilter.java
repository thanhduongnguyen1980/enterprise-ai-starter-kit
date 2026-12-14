package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.ErrorCode;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests carrying an {@code Authorization: Bearer <jwt>} header using RS256 verification.
 * Registered directly inside {@link SecurityConfig} so it runs strictly once inside the SecurityFilterChain.
 * Never logs raw token values.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenVerifier jwtTokenVerifier;
    private final ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider;
    private final ProblemDetailFactory problemDetailFactory;
    private final ObjectMapper objectMapper;
    private final List<PublicEndpoint> publicEndpoints;
    private final List<PublicEndpoint> passwordChangeAllowedEndpoints;

    public JwtAuthenticationFilter(
            JwtTokenVerifier jwtTokenVerifier,
            ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider,
            ProblemDetailFactory problemDetailFactory,
            ObjectMapper objectMapper,
            List<PublicEndpoint> publicEndpoints
    ) {
        this(
                jwtTokenVerifier,
                sessionStatusCheckerProvider,
                problemDetailFactory,
                objectMapper,
                publicEndpoints,
                List.of()
        );
    }

    public JwtAuthenticationFilter(
            JwtTokenVerifier jwtTokenVerifier,
            ObjectProvider<SessionStatusChecker> sessionStatusCheckerProvider,
            ProblemDetailFactory problemDetailFactory,
            ObjectMapper objectMapper,
            List<PublicEndpoint> publicEndpoints,
            List<PublicEndpoint> passwordChangeAllowedEndpoints
    ) {
        this.jwtTokenVerifier = jwtTokenVerifier;
        this.sessionStatusCheckerProvider = sessionStatusCheckerProvider;
        this.problemDetailFactory = problemDetailFactory;
        this.objectMapper = objectMapper;
        this.publicEndpoints = publicEndpoints == null ? List.of() : List.copyOf(publicEndpoints);
        this.passwordChangeAllowedEndpoints = passwordChangeAllowedEndpoints == null
                ? List.of()
                : List.copyOf(passwordChangeAllowedEndpoints);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return matchesAnyEndpoint(request, publicEndpoints);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || authHeader.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        if (!authHeader.startsWith(BEARER_PREFIX)) {
            writeUnauthorized(
                    request,
                    response,
                    CommonErrorCode.AUTH_INVALID_CREDENTIALS,
                    "Authorization header must use Bearer scheme."
            );
            return;
        }

        String rawToken = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (rawToken.isEmpty()) {
            writeUnauthorized(
                    request,
                    response,
                    CommonErrorCode.AUTH_INVALID_CREDENTIALS,
                    "Bearer access token is missing."
            );
            return;
        }

        try {
            AuthenticatedUser authenticatedUser = jwtTokenVerifier.verifyAccessToken(rawToken);
            // Optional revocation check: stays in-process in monolith; decoupled from RS256 verification when extracted.
            SessionStatusChecker sessionChecker = sessionStatusCheckerProvider.getIfAvailable();
            if (sessionChecker != null
                    && authenticatedUser.sessionId() != null
                    && !sessionChecker.isSessionActive(authenticatedUser.sessionId())) {
                SecurityContextHolder.clearContext();
                writeUnauthorized(
                        request,
                        response,
                        CommonErrorCode.AUTH_TOKEN_EXPIRED,
                        "Session has been revoked or expired. Please sign in again."
                );
                return;
            }

            if (authenticatedUser.mustChangePassword() && !isAllowedDuringPasswordChange(request)) {
                SecurityContextHolder.clearContext();
                writeProblem(
                        request,
                        response,
                        HttpStatus.FORBIDDEN,
                        CommonErrorCode.AUTH_PASSWORD_CHANGE_REQUIRED,
                        "Password change is required before accessing this resource."
                );
                return;
            }

            List<GrantedAuthority> grantedAuthorities = new ArrayList<>();
            authenticatedUser.roles().forEach(role -> grantedAuthorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
            authenticatedUser.authorities().forEach(auth -> grantedAuthorities.add(new SimpleGrantedAuthority(auth)));

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(authenticatedUser, null, grantedAuthorities);
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
        } catch (DomainException ex) {
            SecurityContextHolder.clearContext();
            writeUnauthorized(request, response, ex.getErrorCode(), ex.getMessage());
        }
    }

    private boolean isAllowedDuringPasswordChange(HttpServletRequest request) {
        return matchesAnyEndpoint(request, passwordChangeAllowedEndpoints);
    }

    private static boolean matchesAnyEndpoint(HttpServletRequest request, List<PublicEndpoint> endpoints) {
        String method = request.getMethod();
        String path = resolveRequestPath(request);
        for (PublicEndpoint endpoint : endpoints) {
            if (endpoint.method().matches(method) && endpoint.path().equals(path)) {
                return true;
            }
        }
        return false;
    }

    private static String resolveRequestPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isEmpty()) {
            return servletPath;
        }
        String uri = request.getRequestURI();
        if (uri == null) {
            return "";
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private void writeUnauthorized(
            HttpServletRequest request,
            HttpServletResponse response,
            ErrorCode errorCode,
            String detail
    ) throws IOException {
        writeProblem(request, response, HttpStatus.UNAUTHORIZED, errorCode, detail);
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            ErrorCode errorCode,
            String detail
    ) throws IOException {
        ProblemDetail problem = problemDetailFactory.create(
                status,
                errorCode,
                detail,
                request,
                List.of()
        );
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
