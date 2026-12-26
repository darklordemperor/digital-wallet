package com.example.wallet.config.web;

/**
 * Every value the API can return in {@code ProblemDetail.code}, with its HTTP status. Published as the
 * {@code ProblemDetail.code} enum in the OpenAPI document (and from there as a TypeScript union for the frontend).
 * {@code ApiErrorCodeCatalogTest} fails when a code is thrown somewhere but missing here, or listed here but unused.
 */
public enum ApiErrorCode {
    // 400
    VALIDATION_ERROR(400, "A field or parameter is invalid; see detail and errors"),
    MISSING_HEADER(400, "A required header (e.g. Idempotency-Key) is missing"),
    MISSING_PARAMETER(400, "A required query parameter is missing"),
    // 401
    UNAUTHORIZED(401, "Missing or expired access token"),
    INVALID_CREDENTIALS(401, "Wrong email or password"),
    INVALID_REFRESH_TOKEN(401, "Refresh token unknown, expired or already used"),
    SESSION_NOT_FOUND(404, "No such signed-in device of this user"),
    INVALID_MFA_CHALLENGE(401, "Login 2FA challenge expired or used up"),
    // 403
    FORBIDDEN(403, "Authenticated but not allowed (role)"),
    MFA_REQUIRED(403, "A 2FA code is required for this amount"),
    MFA_INVALID(403, "The 2FA code is wrong"),
    INVALID_MFA_CODE(403, "The 2FA code is wrong"),
    OTP_REQUIRED(403, "The email one-time code is required"),
    OTP_INVALID(403, "The email one-time code is wrong"),
    OTP_EXPIRED(403, "The email one-time code expired"),
    // 404
    NOT_FOUND(404, "No endpoint matches the path"),
    USER_NOT_FOUND(404, "User not found"),
    WALLET_NOT_FOUND(404, "Wallet not found"),
    STATEMENT_NOT_FOUND(404, "Monthly statement not found"),
    RECIPIENT_NOT_FOUND(404, "No wallet is linked to the given account, phone or email"),
    TRANSFER_NOT_FOUND(404, "Transfer not found"),
    ALIAS_NOT_FOUND(404, "Linked account not found"),
    SAVED_RECIPIENT_NOT_FOUND(404, "Saved recipient not found"),
    FAVORITE_NOT_FOUND(404, "Favorite not found"),
    SCHEDULED_TRANSFER_NOT_FOUND(404, "Scheduled transfer not found"),
    CARD_NOT_FOUND(404, "Saved card not found"),
    TOPUP_INTENT_NOT_FOUND(404, "Card top-up intent not found"),
    WEBHOOK_NOT_FOUND(404, "Webhook delivery not found"),
    ARCHIVE_NOT_FOUND(404, "This month of the audit log is not archived"),
    RISK_ALERT_NOT_FOUND(404, "Risk alert not found"),
    // 405 / 415
    METHOD_NOT_ALLOWED(405, "HTTP method not supported for the path"),
    UNSUPPORTED_MEDIA_TYPE(415, "Content type not supported; send application/json"),
    // 409
    CONFLICT(409, "Conflicts with current data (concurrent change)"),
    EMAIL_ALREADY_EXISTS(409, "Email already registered"),
    IDEMPOTENCY_KEY_CONFLICT(409, "Idempotency-Key reused with a different request"),
    ALIAS_ALREADY_LINKED(409, "Account or phone already linked to a wallet"),
    TRANSFER_ALREADY_REVERSED(409, "Transfer was already reversed"),
    // 422
    INSUFFICIENT_BALANCE(422, "Balance too low"),
    SELF_TRANSFER_NOT_ALLOWED(422, "Cannot transfer to your own wallet"),
    WALLET_FROZEN(422, "Wallet is frozen"),
    DAILY_LIMIT_EXCEEDED(422, "Daily transfer limit exceeded"),
    INVALID_RECIPIENT(422, "Recipient account, phone or bank is invalid"),
    CURRENT_PASSWORD_INCORRECT(422, "Current password is wrong"),
    PASSKEY_REJECTED(422, "Passkey unknown, signed for another site, or the challenge expired; start again"),
    PASSKEY_NOT_FOUND(404, "Passkey does not exist or belongs to another user"),
    EMAIL_LINK_INVALID(422, "Link from an email is unknown, expired or used"),
    PASSWORD_UNCHANGED(422, "New password equals the current one"),
    MFA_ALREADY_ENABLED(422, "2FA is already on"),
    MFA_NOT_ENABLED(422, "2FA is not on"),
    MFA_SETUP_REQUIRED(422, "Start 2FA set-up first"),
    ALIAS_LIMIT_REACHED(422, "Too many linked accounts"),
    SAVED_RECIPIENT_LIMIT_REACHED(422, "Too many saved recipients"),
    FAVORITE_LIMIT_REACHED(422, "Too many favorites"),
    SCHEDULE_LIMIT_REACHED(422, "Too many open scheduled transfers"),
    SCHEDULE_INVALID_STATE(422, "Action not allowed in the schedule's current state"),
    SCHEDULE_NOT_CANCELLABLE(422, "Schedule can no longer be cancelled"),
    SCHEDULE_EXPIRED(422, "Schedule has no future occurrence"),
    BANK_TRANSFERS_UNAVAILABLE(422, "Transfers to other banks are switched off"),
    REVERSAL_INSUFFICIENT_BALANCE(422, "Recipient balance too low to reverse"),
    // 423 / 429
    ACCOUNT_LOCKED(423, "Too many failed logins; see Retry-After"),
    RATE_LIMITED(429, "Too many requests; see Retry-After"),
    // 5xx
    INTERNAL_ERROR(500, "Unexpected server error; quote requestId"),
    SERVICE_UNAVAILABLE(503, "Database unavailable; retry after Retry-After"),
    DATABASE_BUSY(503, "Lock or statement timeout; nothing changed, safe to retry with the same Idempotency-Key");

    private final int status;
    private final String summary;

    ApiErrorCode(int status, String summary) {
        this.status = status;
        this.summary = summary;
    }

    public int status() {
        return status;
    }

    public String summary() {
        return summary;
    }
}
