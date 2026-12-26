package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.usecase.AuthResult;
import com.example.wallet.identity.application.usecase.LoginOutcome;
import com.example.wallet.identity.application.usecase.LoginUseCase;
import com.example.wallet.identity.application.usecase.LogoutUseCase;
import com.example.wallet.identity.application.usecase.RefreshResult;
import com.example.wallet.identity.application.usecase.RefreshTokenUseCase;
import com.example.wallet.identity.application.usecase.RegisterUseCase;
import com.example.wallet.identity.application.usecase.ResetPasswordUseCase;
import com.example.wallet.identity.application.usecase.VerifyEmailUseCase;
import com.example.wallet.identity.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.shared.config.RequestIdFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Registration, login, and refresh token rotation")
@SecurityRequirements
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";
    private static final String IDLE_HEADER = "X-Idle-Seconds";

    private final RegisterUseCase registerUseCase;
    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final LogoutUseCase logoutUseCase;
    private final RefreshTokenCookie refreshTokenCookie;
    private final ResetPasswordUseCase resetPasswordUseCase;
    private final VerifyEmailUseCase verifyEmailUseCase;
    private final AsyncTaskExecutor background;

    public AuthController(
            RegisterUseCase registerUseCase,
            LoginUseCase loginUseCase,
            RefreshTokenUseCase refreshTokenUseCase,
            LogoutUseCase logoutUseCase,
            RefreshTokenCookie refreshTokenCookie,
            ResetPasswordUseCase resetPasswordUseCase,
            VerifyEmailUseCase verifyEmailUseCase,
            @Qualifier("applicationTaskExecutor") AsyncTaskExecutor background) {
        this.resetPasswordUseCase = resetPasswordUseCase;
        this.verifyEmailUseCase = verifyEmailUseCase;
        this.background = background;
        this.registerUseCase = registerUseCase;
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.logoutUseCase = logoutUseCase;
        this.refreshTokenCookie = refreshTokenCookie;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new user and create a wallet automatically")
    public AuthResponse register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        AuthResult result = registerUseCase.execute(
                request.email(), request.password(), request.fullName(), userAgent(httpRequest), requestId);
        return startSession(result, httpRequest, httpResponse);
    }

    @PostMapping("/login")
    @Operation(
            summary = "Authenticate with email and password",
            description = "Returns a session, or {mfaRequired: true, challengeToken} when 2FA is on;"
                    + " finish with POST /auth/login/mfa.")
    public Object login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        LoginOutcome outcome = loginUseCase.execute(
                request.email(),
                request.password(),
                userAgent(httpRequest),
                MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
        return switch (outcome) {
            case LoginOutcome.Authenticated authenticated ->
                startSession(authenticated.result(), httpRequest, httpResponse);
            case LoginOutcome.MfaRequired mfa -> new MfaChallengeResponse(true, mfa.challengeToken(), mfa.expiresIn());
        };
    }

    @PostMapping("/login/mfa")
    @Operation(summary = "Second sign-in step: redeem the challenge with a 6-digit code or a recovery code")
    public AuthResponse loginMfa(
            @Valid @RequestBody MfaLoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthResult result = loginUseCase.completeMfa(
                request.challengeToken(),
                request.code(),
                userAgent(httpRequest),
                MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
        return startSession(result, httpRequest, httpResponse);
    }

    private AuthResponse startSession(
            AuthResult result, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        refreshTokenCookie.write(result.refreshToken(), httpRequest, httpResponse);
        return AuthResponse.from(result);
    }

    public record MfaLoginRequest(
            @NotBlank @Size(max = 128) String challengeToken,
            @NotBlank @Size(max = 16) String code) {}

    public record MfaChallengeResponse(boolean mfaRequired, String challengeToken, long expiresIn) {}

    @PostMapping("/refresh")
    @Operation(
            summary = "Rotate the refresh token cookie and issue a new access token",
            description = "Needs the refresh token cookie and the XSRF-TOKEN cookie's value in X-XSRF-TOKEN.")
    @Parameter(name = CSRF_HEADER, in = ParameterIn.HEADER, required = true, schema = @Schema(type = "string"))
    @Parameter(
            name = IDLE_HEADER,
            in = ParameterIn.HEADER,
            description = "Seconds since the user last did something. Too many end the session. Missing means none.",
            schema = @Schema(type = "integer", minimum = "0"))
    public RefreshResponse refresh(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        RefreshResult result = refreshTokenUseCase.execute(refreshToken, idle(httpRequest), requestId);
        refreshTokenCookie.write(result.refreshToken(), httpRequest, httpResponse);
        return new RefreshResponse(result.accessToken(), result.tokenType(), result.expiresIn());
    }

    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            summary = "Send a link for a new password, if the email has an account",
            description = "The answer is the same in any case, so it does not tell which emails have an account.")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        // After the answer: only an account that exists causes work, and that must not be measurable.
        background.execute(() -> {
            try {
                resetPasswordUseCase.request(request.email(), requestId);
            } catch (RuntimeException ex) {
                log.error("The link for a new password was not sent, request {}", requestId, ex);
            }
        });
    }

    @PostMapping("/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Set a new password with the token of the link; signs out all devices")
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        resetPasswordUseCase.reset(request.token(), request.newPassword(), MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    // POST, although it is a link in an email: programs that check emails open links, and would use this one up.
    @PostMapping("/email/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Confirm an email address with the token of the link")
    public void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        verifyEmailUseCase.confirm(request.token(), MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    public record ForgotPasswordRequest(
            @NotBlank @Email @Size(max = 255) String email) {}

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 128) String token,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {}

    public record VerifyEmailRequest(
            @NotBlank @Size(max = 128) String token) {}

    private static String userAgent(HttpServletRequest request) {
        return request.getHeader(HttpHeaders.USER_AGENT);
    }

    /** Pages of the previous version do not send it. They count as active, as before. */
    private static Duration idle(HttpServletRequest request) {
        String seconds = request.getHeader(IDLE_HEADER);
        return seconds != null && seconds.matches("\\d{1,9}")
                ? Duration.ofSeconds(Long.parseLong(seconds))
                : Duration.ZERO;
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Revoke the refresh token and clear its cookie (idempotent, 204 even without a cookie)",
            description = "Needs the XSRF-TOKEN cookie's value in X-XSRF-TOKEN.")
    @Parameter(name = CSRF_HEADER, in = ParameterIn.HEADER, required = true, schema = @Schema(type = "string"))
    public void logout(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        if (refreshToken != null && !refreshToken.isBlank()) {
            logoutUseCase.execute(refreshToken, requestId);
        }
        refreshTokenCookie.clear(httpRequest, httpResponse);
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 120) String fullName) {}

    public record LoginRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 128) String password) {}

    public record UserSummary(UUID id, String email, String fullName, String role) {}

    public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserSummary user, UUID walletId) {

        static AuthResponse from(AuthResult result) {
            return new AuthResponse(
                    result.accessToken(),
                    result.tokenType(),
                    result.expiresIn(),
                    new UserSummary(
                            result.user().id(),
                            result.user().email(),
                            result.user().fullName(),
                            result.user().role()),
                    result.walletId());
        }
    }

    public record RefreshResponse(String accessToken, String tokenType, long expiresIn) {}
}
