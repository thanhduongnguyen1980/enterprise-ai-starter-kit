package com.enterprise.tfx.auth.infrastructure;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Masks client IP addresses and sanitizes User-Agent strings before storing in user_sessions or audit metadata.
 */
@Component
public class ClientMetadataSanitizer {

    private static final int MAX_USER_AGENT_LENGTH = 160;

    public String extractMaskedIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String rawIp = request.getRemoteAddr();
        return maskIpAddress(rawIp);
    }

    public String maskIpAddress(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) {
            return null;
        }
        String trimmed = rawIp.trim();
        if (trimmed.contains(".")) {
            String[] octets = trimmed.split("\\.");
            if (octets.length == 4) {
                return octets[0] + "." + octets[1] + ".x.x";
            }
        }
        if (trimmed.contains(":")) {
            String[] segments = trimmed.split(":");
            if (segments.length >= 2) {
                return segments[0] + ":" + segments[1] + "::xxxx";
            }
            return "::xxxx";
        }
        return "masked";
    }

    public String sanitizeUserAgent(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        return sanitizeUserAgentValue(request.getHeader("User-Agent"));
    }

    public String sanitizeUserAgentValue(String rawUserAgent) {
        if (rawUserAgent == null || rawUserAgent.isBlank()) {
            return null;
        }
        String sanitized = rawUserAgent.replaceAll("[\\r\\n\\t\\p{Cntrl}]+", " ").trim();
        if (sanitized.length() > MAX_USER_AGENT_LENGTH) {
            return sanitized.substring(0, MAX_USER_AGENT_LENGTH);
        }
        return sanitized;
    }
}
