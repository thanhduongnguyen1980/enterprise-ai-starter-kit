package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.ClientContext;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;

final class ClientContextResolver {

    private ClientContextResolver() {
    }

    static ClientContext resolve(HttpServletRequest request, ClientMetadataSanitizer sanitizer) {
        String traceId = TraceCorrelationFilter.resolveCurrentTraceId(request);
        return new ClientContext(
                sanitizer.extractMaskedIp(request),
                sanitizer.sanitizeUserAgent(request),
                traceId
        );
    }
}
