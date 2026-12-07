package com.example.bank.common.config.security;

import org.springframework.http.HttpMethod;

import java.util.List;

/**
 * The only API endpoints that can be called without signing in. Everything else needs a valid
 * access token, on top of each endpoint's own @PreAuthorize role check.
 * PublicEndpointsTest fails when a controller adds @PermitAll without being listed here.
 */
public final class PublicEndpoints {

    private PublicEndpoints() {}

    public record Endpoint(HttpMethod method, String path) {}

    /** Paths are relative to api.prefix. */
    public static final List<Endpoint> API = List.of(
            // User sign-in, sign-up, password reset
            new Endpoint(HttpMethod.POST, "/auth/request-login-otp"),
            new Endpoint(HttpMethod.POST, "/auth/signin"),
            new Endpoint(HttpMethod.POST, "/auth/signup"),
            new Endpoint(HttpMethod.POST, "/auth/refresh-token"),
            new Endpoint(HttpMethod.POST, "/auth/reset"),
            new Endpoint(HttpMethod.POST, "/otp/request"),
            new Endpoint(HttpMethod.POST, "/otp/request-otp"),

            // Admin sign-in
            new Endpoint(HttpMethod.POST, "/admin/auth/request-login-otp"),
            new Endpoint(HttpMethod.POST, "/admin/auth/signin"),

            // Announcements are shown to guests too
            new Endpoint(HttpMethod.GET, "/announcements/list"),

            // Infini webhook: authenticated by its HMAC signature, not by JWT
            new Endpoint(HttpMethod.POST, "/webhook/infini")
    );

    /** Outside api.prefix: API docs and Spring's error page (used when a public request fails). */
    public static final String[] OTHER = {
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/error"
    };
}
