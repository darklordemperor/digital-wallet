package com.example.wallet.identity.application.usecase;

/** Result of the password step: either a session, or a challenge to finish with a one-time code. */
public sealed interface LoginOutcome {

    record Authenticated(AuthResult result) implements LoginOutcome {}

    /** @param challengeToken opaque, single-use, short-lived; redeem at {@code /auth/login/mfa} */
    record MfaRequired(String challengeToken, long expiresIn) implements LoginOutcome {}
}
