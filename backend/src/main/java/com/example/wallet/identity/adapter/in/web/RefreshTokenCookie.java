package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.port.out.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * Keeps the refresh token in an HttpOnly cookie, so a script on the page cannot read it. The browser sends it by
 * itself, so each new cookie comes with a new CSRF token that the page has to send back in a header.
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "wallet_refresh_token";
    private static final String PATH = "/api/v1/auth";

    private final CsrfTokenRepository csrfTokenRepository;
    private final Duration timeToLive;
    private final boolean secure;

    public RefreshTokenCookie(
            CsrfTokenRepository csrfTokenRepository,
            TokenService tokenService,
            @Value("${wallet.security.secure-cookies:true}") boolean secure) {
        this.csrfTokenRepository = csrfTokenRepository;
        this.timeToLive = Duration.ofSeconds(tokenService.refreshTokenTtlSeconds());
        this.secure = secure;
    }

    void write(String refreshToken, HttpServletRequest request, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(refreshToken, timeToLive));
        csrfTokenRepository.saveToken(csrfTokenRepository.generateToken(request), request, response);
    }

    void clear(HttpServletRequest request, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO));
        csrfTokenRepository.saveToken(null, request, response);
    }

    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
