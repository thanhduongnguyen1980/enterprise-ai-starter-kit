package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.ClientContext;
import com.enterprise.tfx.auth.infrastructure.ClientMetadataSanitizer;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;

final class ClientContextResolver {

    private ClientContextResolver() {
    }

    static ClientContext resolve(HttpServletRequest request, ClientMetadataSanitizer sanitizer) {
        String traceId = MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
        if ((traceId == null || traceId.isBlank()) && request != null) {
            Object attr = request.getAttribute(TraceCorrelationFilter.REQUEST_TRACE_ID_ATTR);
            if (attr instanceof String attrTrace && !attrTrace.isBlank()) {
                traceId = attrTrace;
            }
        }
        return new ClientContext(
                sanitizer.extractMaskedIp(request),
                sanitizer.sanitizeUserAgent(request),
                traceId
        );
    }
}
