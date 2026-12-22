package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.MfaRepository;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.AccountLockedException;
import com.example.wallet.identity.domain.exception.InvalidCredentialsException;
import com.example.wallet.identity.domain.exception.InvalidMfaChallengeException;
import com.example.wallet.identity.domain.model.MfaChallenge;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginUseCase {

    static final Duration MFA_CHALLENGE_TTL = Duration.ofMinutes(5);
    static final int MFA_MAX_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final MfaRepository mfaRepository;
    private final MfaVerifier mfaVerifier;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final Clock clock;
    private final int maxFailedAttempts;
    private final Duration lockDuration;
    private final SecureRandom random = new SecureRandom();

    public LoginUseCase(
            UserRepository userRepository,
            WalletRepository walletRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuditLogRepository auditLogRepository,
            MfaRepository mfaRepository,
            MfaVerifier mfaVerifier,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            Clock clock,
            @Value("${wallet.auth.lockout.max-failed-attempts:5}") int maxFailedAttempts,
            @Value("${wallet.auth.lockout.duration:PT15M}") Duration lockDuration) {
        if (maxFailedAttempts < 1) {
            throw new IllegalStateException("wallet.auth.lockout.max-failed-attempts must be >= 1");
        }
        if (lockDuration.isNegative() || lockDuration.isZero()) {
            throw new IllegalStateException("wallet.auth.lockout.duration must be positive");
        }
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.mfaRepository = mfaRepository;
        this.mfaVerifier = mfaVerifier;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
        this.clock = clock;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockDuration = lockDuration;
    }

    /** Password step. With 2FA on, returns a challenge instead of a session. */
    // noRollbackFor: the failed-attempt counter, the lock and their audit rows must commit although we answer 401/423.
    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public LoginOutcome execute(String email, String rawPassword, String requestId) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail).orElseThrow(InvalidCredentialsException::new);
        Instant now = Instant.now(clock);
        requireNotLocked(user, now);

        if (!passwordHasher.matches(rawPassword, user.passwordHash())) {
            handleFailedAttempt(user, now, requestId);
        }

        if (mfaVerifier.isEnabled(user.id())) {
            // The failed-attempt counter is cleared only after the second factor succeeds.
            String token = randomToken();
            mfaRepository.insertChallenge(user.id(), tokenService.hashRefreshToken(token), now.plus(MFA_CHALLENGE_TTL));
            return new LoginOutcome.MfaRequired(token, MFA_CHALLENGE_TTL.toSeconds());
        }
        userRepository.resetFailedLogins(user.id());
        return new LoginOutcome.Authenticated(issueSession(user, now));
    }

    /** Second step: redeems a challenge with a TOTP or recovery code. Wrong codes also count towards the lockout. */
    @Transactional(
            noRollbackFor = {
                InvalidMfaChallengeException.class,
                InvalidCredentialsException.class,
                AccountLockedException.class
            })
    public AuthResult completeMfa(String challengeToken, String code, String requestId) {
        Instant now = Instant.now(clock);
        MfaChallenge challenge = mfaRepository
                .findChallengeForUpdate(tokenService.hashRefreshToken(challengeToken))
                .filter(c -> c.usable(now, MFA_MAX_ATTEMPTS))
                .orElseThrow(InvalidMfaChallengeException::new);
        User user = userRepository.findById(challenge.userId()).orElseThrow(InvalidMfaChallengeException::new);
        requireNotLocked(user, now);

        if (!mfaVerifier.verify(user.id(), code)) {
            mfaRepository.incrementChallengeAttempts(challenge.id());
            auditLogRepository.insert(new AuditLog(user.id(), "MFA_FAILED", "USER", user.id(), requestId, null));
            boolean lockedNow = userRepository.recordFailedLogin(user.id(), maxFailedAttempts, lockUntil(now));
            if (lockedNow) {
                throw new AccountLockedException(lockUntil(now));
            }
            throw new InvalidMfaChallengeException("The code is not valid. Try the current code from your app.");
        }
        mfaRepository.consumeChallenge(challenge.id(), now);
        userRepository.resetFailedLogins(user.id());
        return issueSession(user, now);
    }

    private void requireNotLocked(User user, Instant now) {
        Optional<Instant> lockedUntil = userRepository.findLockedUntil(user.id());
        if (lockedUntil.isPresent() && lockedUntil.get().isAfter(now)) {
            // Rejected without checking the password, so a locked account cannot be used as a guessing oracle.
            throw new AccountLockedException(lockedUntil.get());
        }
    }

    private AuthResult issueSession(User user, Instant now) {
        Wallet wallet = walletRepository
                .findByUserId(user.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found for user."));

        String accessToken = tokenService.generateAccessToken(user);
        String rawRefreshToken = tokenService.generateRefreshToken();
        String refreshTokenHash = tokenService.hashRefreshToken(rawRefreshToken);
        Instant expiresAt = now.plusSeconds(tokenService.refreshTokenTtlSeconds());
        refreshTokenRepository.insert(user.id(), refreshTokenHash, expiresAt);

        return new AuthResult(
                accessToken, rawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds(), user, wallet.id());
    }

    private void handleFailedAttempt(User user, Instant now, String requestId) {
        Instant lockUntil = lockUntil(now);
        boolean lockedNow = userRepository.recordFailedLogin(user.id(), maxFailedAttempts, lockUntil);
        auditLogRepository.insert(new AuditLog(user.id(), "LOGIN_FAILED", "USER", user.id(), requestId, null));
        if (lockedNow) {
            auditLogRepository.insert(new AuditLog(
                    user.id(),
                    "ACCOUNT_LOCKED",
                    "USER",
                    user.id(),
                    requestId,
                    "{\"lockedUntil\":\"" + lockUntil + "\"}"));
            throw new AccountLockedException(lockUntil);
        }
        throw new InvalidCredentialsException();
    }

    private Instant lockUntil(Instant now) {
        return now.plus(lockDuration).truncatedTo(ChronoUnit.MICROS);
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
