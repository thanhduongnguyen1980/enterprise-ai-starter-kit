package com.enterprise.tfx.common.security;

import com.enterprise.tfx.common.api.ErrorCode;
import com.enterprise.tfx.common.api.ProblemDetailFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

/**
 * Package-private RFC 7807 response writer shared by {@link SecurityConfig} and {@link JwtAuthenticationFilter}.
 */
final class SecurityProblemWriter {

    private SecurityProblemWriter() {
    }

    static void writeProblem(
            ProblemDetailFactory problemDetailFactory,
            ObjectMapper objectMapper,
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
