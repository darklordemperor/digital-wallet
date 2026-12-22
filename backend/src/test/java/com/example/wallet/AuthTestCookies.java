package com.example.wallet;

import com.example.wallet.identity.adapter.in.web.RefreshTokenCookie;
import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Sends the refresh token and CSRF cookies of an earlier response the way a browser and the frontend do. */
final class AuthTestCookies {

    private static final String CSRF_COOKIE = "XSRF-TOKEN";

    private AuthTestCookies() {}

    static String refreshToken(MockHttpServletResponse response) {
        return response.getCookie(RefreshTokenCookie.NAME).getValue();
    }

    static MockHttpServletRequestBuilder withRefreshToken(MockHttpServletRequestBuilder request, String refreshToken) {
        return request.cookie(new Cookie(RefreshTokenCookie.NAME, refreshToken), new Cookie(CSRF_COOKIE, "csrf"))
                .header("X-XSRF-TOKEN", "csrf");
    }
}
