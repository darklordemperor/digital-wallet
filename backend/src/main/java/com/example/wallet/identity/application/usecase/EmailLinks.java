package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.EmailLinkRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.domain.exception.EmailLinkInvalidException;
import com.example.wallet.identity.domain.model.EmailLinkPurpose;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Makes and redeems the links in emails. Runs in the caller's transaction. */
@Component
public class EmailLinks {

    /** Nobody can fill somebody else's inbox faster than this. */
    static final Duration PAUSE = Duration.ofMinutes(1);

    private final EmailLinkRepository repository;
    private final TokenService tokenService;
    private final Clock clock;
    private final String publicUrl;

    public EmailLinks(
            EmailLinkRepository repository,
            TokenService tokenService,
            Clock clock,
            @Value("${wallet.public-url}") String publicUrl) {
        this.repository = repository;
        this.tokenService = tokenService;
        this.clock = clock;
        this.publicUrl = publicUrl;
    }

    /**
     * The address of the site is a setting. Taken from the request, a caller could make us send links that lead to
     * another site. The token is behind {@code #}, which browsers never send to a server, so it is in no access log.
     *
     * @return empty if the user got such a link a moment ago
     */
    public Optional<String> create(UUID userId, EmailLinkPurpose purpose, String path) {
        Instant now = Instant.now(clock);
        if (repository.wasIssuedSince(userId, purpose, now.minus(PAUSE))) {
            return Optional.empty();
        }
        String token = tokenService.generateRefreshToken();
        repository.insert(userId, purpose, tokenService.hashRefreshToken(token), now.plus(purpose.validity()));
        return Optional.of(publicUrl + path + "#token=" + token);
    }

    public UUID redeem(String token, EmailLinkPurpose purpose) {
        return repository
                .redeem(tokenService.hashRefreshToken(token), purpose, Instant.now(clock))
                .orElseThrow(EmailLinkInvalidException::new);
    }

    public void cancelOpen(UUID userId, EmailLinkPurpose purpose) {
        repository.cancelOpen(userId, purpose, Instant.now(clock));
    }
}
