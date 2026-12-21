package com.uet.lms.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class CookieService {
    private final boolean prod;
    private final long expiryMs;

    public CookieService(@Value("${lms.prod:false}") boolean prod,
                         @Value("${lms.jwt.expiry-ms}") long expiryMs) {
        this.prod = prod;
        this.expiryMs = expiryMs;
    }

    public void setToken(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from("token", token)
                .httpOnly(true)
                .secure(prod)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofMillis(expiryMs))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clear(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from("token", "")
                .httpOnly(true)
                .secure(prod)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
