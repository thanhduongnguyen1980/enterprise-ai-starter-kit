package com.enterprise.tfx.common.api;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

@Component
public class ProblemDetailFactory {

    public ProblemDetail create(
            HttpStatus status,
            ErrorCode errorCode,
            String detail,
            HttpServletRequest request,
            List<FieldValidationError> errors
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(errorCode.typeUri()));
        problem.setTitle(errorCode.defaultTitle());
        if (request != null && request.getRequestURI() != null) {
            try {
                problem.setInstance(URI.create(request.getRequestURI()));
            } catch (IllegalArgumentException ignored) {
                problem.setInstance(URI.create("/invalid-uri"));
            }
        }
        problem.setProperty("errorCode", errorCode.code());
        problem.setProperty("traceId", TraceCorrelationFilter.resolveCurrentTraceId(request));
        problem.setProperty("errors", errors == null ? List.of() : List.copyOf(errors));
        return problem;
    }
}
