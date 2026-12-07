package com.example.bank.common.config.security;

import com.example.bank.common.config.security.cookie.RefreshTokenCookieProperties;
import com.example.bank.common.config.security.cookie.RefreshTokenCookies;
import com.example.bank.common.config.security.jwt.JwtProperties;
import com.example.bank.dto.response.auth.SigninResponse;
import com.example.bank.dto.response.auth.TokenResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenCookiesTest {

    private RefreshTokenCookies cookies() {
        JwtProperties jwt = new JwtProperties();
        jwt.setRefreshTtl(Duration.ofDays(7));
        return new RefreshTokenCookies(new RefreshTokenCookieProperties(), jwt);
    }

    @Test void createdCookieIsHttpOnlyAndScopedToAuth() {
        String header = cookies().create("abc");

        assertTrue(header.startsWith("refresh_token=abc"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("Secure"));
        assertTrue(header.contains("SameSite=Lax"));
        assertTrue(header.contains("Path=/api/v1/auth"));
        assertTrue(header.contains("Max-Age=604800"));
    }

    @Test void clearedCookieExpiresImmediately() {
        String header = cookies().clear();

        assertTrue(header.startsWith("refresh_token=;"));
        assertTrue(header.contains("Max-Age=0"));
        assertTrue(header.contains("Path=/api/v1/auth"));
    }

    @Test void readsTheTokenFromTheRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertNull(cookies().read(request));

        request.setCookies(new Cookie("other", "x"), new Cookie("refresh_token", "abc"));
        assertEquals("abc", cookies().read(request));
    }

    @Test void refreshTokenIsNotInTheResponseBody() throws Exception {
        SigninResponse response = SigninResponse.builder()
                .status(200)
                .tokens(new TokenResponse("access", "refresh"))
                .build();

        String json = new ObjectMapper().writeValueAsString(response);

        assertTrue(json.contains("\"access_token\":\"access\""));
        assertFalse(json.contains("refresh"));
    }
}
