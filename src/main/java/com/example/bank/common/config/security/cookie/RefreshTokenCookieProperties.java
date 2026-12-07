package com.example.bank.common.config.security.cookie;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cookie that carries the refresh token. HttpOnly, so scripts on the page cannot read it.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "auth.refresh-cookie")
public class RefreshTokenCookieProperties {

    @NotBlank
    private String name = "refresh_token";

    // Only sent to the auth endpoints that need it (refresh and logout).
    @NotBlank
    private String path = "/api/v1/auth";

    // Browsers also accept Secure cookies from http://localhost.
    private boolean secure = true;

    // Lax: the site and the API are the same site, and other sites cannot POST with it.
    @NotBlank
    private String sameSite = "Lax";

    // Empty means the API host only.
    private String domain;
}
