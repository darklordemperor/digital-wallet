package com.example.wallet.identity.adapter.in.security;

import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenService tokenService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;
    private final HandlerExceptionResolver exceptionResolver;

    public JwtAuthenticationFilter(
            TokenService tokenService,
            RefreshTokenRepository refreshTokenRepository,
            Clock clock,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
        this.tokenService = tokenService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            Optional<AuthenticatedUser> found;
            try {
                found = tokenService.parseAccessToken(token).filter(this::sessionIsActive);
            } catch (DataAccessException ex) {
                // A filter runs before the exception handlers. Ask them, so an outage is a 503 here as well.
                exceptionResolver.resolveException(request, response, null, ex);
                return;
            }
            found.ifPresent(user -> {
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.role()));
                var authentication = new UsernamePasswordAuthenticationToken(user, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            });
        }
        filterChain.doFilter(request, response);
    }

    /** Without this, a device that was signed out from another one could go on until its access token expires. */
    private boolean sessionIsActive(AuthenticatedUser user) {
        return user.sessionId() == null || refreshTokenRepository.isSessionActive(user.sessionId(), Instant.now(clock));
    }
}
