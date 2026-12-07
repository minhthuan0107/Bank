package com.example.bank.common.config.security.cookie;

import com.example.bank.common.config.security.jwt.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;

@Component
@RequiredArgsConstructor
public class RefreshTokenCookies {

    private final RefreshTokenCookieProperties properties;
    private final JwtProperties jwtProperties;

    /** Set-Cookie value that stores the refresh token for as long as it is valid. */
    public String create(String refreshToken) {
        return build(refreshToken, jwtProperties.getRefreshTtl()).toString();
    }

    /** Set-Cookie value that removes the cookie. */
    public String clear() {
        return build("", Duration.ZERO).toString();
    }

    /** The refresh token sent by the browser, or null. */
    public String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies)
                .filter(cookie -> properties.getName().equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(properties.getName(), value)
                .httpOnly(true)
                .secure(properties.isSecure())
                .sameSite(properties.getSameSite())
                .path(properties.getPath())
                .maxAge(maxAge);
        if (properties.getDomain() != null && !properties.getDomain().isBlank()) {
            builder.domain(properties.getDomain());
        }
        return builder.build();
    }
}
