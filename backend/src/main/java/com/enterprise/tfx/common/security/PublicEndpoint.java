package com.enterprise.tfx.common.security;

import org.springframework.http.HttpMethod;

public record PublicEndpoint(HttpMethod method, String path) {
}
