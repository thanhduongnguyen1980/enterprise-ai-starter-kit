package com.enterprise.tfx.common.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Guarantees a W3C-compatible traceId exists in MDC and request attributes for structured logs,
 * RFC 7807 error responses, and immutable audit events.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class TraceCorrelationFilter extends OncePerRequestFilter {

    public static final String TRACEPARENT_HEADER = "traceparent";
    public static final String RESPONSE_TRACE_ID_HEADER = "X-Trace-Id";
    public static final String MDC_TRACE_ID_KEY = "traceId";
    public static final String REQUEST_TRACE_ID_ATTR = "tfx.traceId";

    private static final Pattern W3C_TRACEPARENT = Pattern.compile(
            "^(?!ff)[0-9a-f]{2}-([0-9a-f]{32})-[0-9a-f]{16}-[0-9a-f]{2}$"
    );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        boolean putIntoMdc = false;
        String traceId = MDC.get(MDC_TRACE_ID_KEY);
        if (traceId == null || traceId.isBlank()) {
            traceId = extractFromTraceparent(request.getHeader(TRACEPARENT_HEADER));
            if (traceId == null) {
                traceId = UUID.randomUUID().toString().replace("-", "");
            }
            MDC.put(MDC_TRACE_ID_KEY, traceId);
            putIntoMdc = true;
        }
        request.setAttribute(REQUEST_TRACE_ID_ATTR, traceId);
        response.setHeader(RESPONSE_TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (putIntoMdc) {
                MDC.remove(MDC_TRACE_ID_KEY);
            }
        }
    }

    public static String resolveCurrentTraceId(HttpServletRequest request) {
        String traceId = MDC.get(MDC_TRACE_ID_KEY);
        if (traceId != null && !traceId.isBlank()) {
            return traceId;
        }
        if (request != null) {
            Object attr = request.getAttribute(REQUEST_TRACE_ID_ATTR);
            if (attr instanceof String attrTrace && !attrTrace.isBlank()) {
                return attrTrace;
            }
        }
        return "unknown";
    }

    static String extractFromTraceparent(String traceparent) {
        if (traceparent == null || traceparent.isBlank()) {
            return null;
        }
        Matcher matcher = W3C_TRACEPARENT.matcher(traceparent.trim().toLowerCase(Locale.ROOT));
        if (matcher.matches()) {
            String candidate = matcher.group(1);
            if (!"00000000000000000000000000000000".equals(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
