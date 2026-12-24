package com.example.notification.config;

import com.example.notification.domain.AuthenticatedUser;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * Checks the wallet's access tokens with its public key. This service can read who the user is, but it cannot make a
 * token.
 */
@Configuration
class AccessTokens {

    /**
     * The keys are fetched when the first token arrives, and again every few minutes or when a token names an unknown
     * key, which is how a new key gets here within seconds. While the wallet is down, the last known keys stay in use.
     */
    @Bean
    JwtDecoder jwtDecoder(@Value("${notification.jwks-uri}") String jwksUri) throws MalformedURLException {
        var keys = JWKSourceBuilder.<SecurityContext>create(
                        URI.create(jwksUri).toURL(), new DefaultResourceRetriever(1000, 2000, 50 * 1024))
                // Tokens with made-up key ids must not make this service call the wallet all the time.
                .rateLimited(5_000)
                .outageTolerantForever()
                .build();
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keys));
        // Spring checks the lifetime and reports it better.
        processor.setJWTClaimsSetVerifier((claims, context) -> {});
        return new NimbusJwtDecoder(processor);
    }

    static AbstractAuthenticationToken authenticate(Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        if (role == null || jwt.getExpiresAt() == null) {
            throw new InvalidBearerTokenException("The token has no role or no end");
        }
        try {
            return new UsernamePasswordAuthenticationToken(
                    new AuthenticatedUser(UUID.fromString(jwt.getSubject()), role),
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidBearerTokenException("The token has no user id", ex);
        }
    }
}
