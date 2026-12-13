package com.enterprise.tfx.common.api;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

@Component
public class ProblemDetailFactory {

    public ProblemDetail create(
            HttpStatus status,
            ApiErrorCode errorCode,
            String detail,
            HttpServletRequest request,
            List<FieldValidationError> errors
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(errorCode.typeUri()));
        problem.setTitle(errorCode.defaultTitle());
        if (request != null && request.getRequestURI() != null) {
            problem.setInstance(URI.create(request.getRequestURI()));
        }
        problem.setProperty("errorCode", errorCode.name());
        problem.setProperty("traceId", resolveTraceId(request));
        problem.setProperty("errors", errors == null ? List.of() : List.copyOf(errors));
        return problem;
    }

    private String resolveTraceId(HttpServletRequest request) {
        String traceId = MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
        if (traceId != null && !traceId.isBlank()) {
            return traceId;
        }
        if (request != null) {
            Object attr = request.getAttribute(TraceCorrelationFilter.REQUEST_TRACE_ID_ATTR);
            if (attr instanceof String attrTrace && !attrTrace.isBlank()) {
                return attrTrace;
            }
        }
        return "unknown";
    }
}
