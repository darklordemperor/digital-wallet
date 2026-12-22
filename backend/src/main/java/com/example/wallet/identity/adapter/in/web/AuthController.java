package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.usecase.AuthResult;
import com.example.wallet.identity.application.usecase.LoginOutcome;
import com.example.wallet.identity.application.usecase.LoginUseCase;
import com.example.wallet.identity.application.usecase.LogoutUseCase;
import com.example.wallet.identity.application.usecase.RefreshResult;
import com.example.wallet.identity.application.usecase.RefreshTokenUseCase;
import com.example.wallet.identity.application.usecase.RegisterUseCase;
import com.example.wallet.shared.config.RequestIdFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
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

    private final RegisterUseCase registerUseCase;
    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final LogoutUseCase logoutUseCase;

    public AuthController(
            RegisterUseCase registerUseCase,
            LoginUseCase loginUseCase,
            RefreshTokenUseCase refreshTokenUseCase,
            LogoutUseCase logoutUseCase) {
        this.registerUseCase = registerUseCase;
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.logoutUseCase = logoutUseCase;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new user and create a wallet automatically")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        AuthResult result = registerUseCase.execute(request.email(), request.password(), request.fullName(), requestId);
        return AuthResponse.from(result);
    }

    @PostMapping("/login")
    @Operation(
            summary = "Authenticate with email and password",
            description = "Returns a session, or {mfaRequired: true, challengeToken} when 2FA is on;"
                    + " finish with POST /auth/login/mfa.")
    public Object login(@Valid @RequestBody LoginRequest request) {
        LoginOutcome outcome =
                loginUseCase.execute(request.email(), request.password(), MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
        return switch (outcome) {
            case LoginOutcome.Authenticated authenticated -> AuthResponse.from(authenticated.result());
            case LoginOutcome.MfaRequired mfa -> new MfaChallengeResponse(true, mfa.challengeToken(), mfa.expiresIn());
        };
    }

    @PostMapping("/login/mfa")
    @Operation(summary = "Second sign-in step: redeem the challenge with a 6-digit code or a recovery code")
    public AuthResponse loginMfa(@Valid @RequestBody MfaLoginRequest request) {
        AuthResult result = loginUseCase.completeMfa(
                request.challengeToken(), request.code(), MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
        return AuthResponse.from(result);
    }

    public record MfaLoginRequest(
            @NotBlank @Size(max = 128) String challengeToken,
            @NotBlank @Size(max = 16) String code) {}

    public record MfaChallengeResponse(boolean mfaRequired, String challengeToken, long expiresIn) {}

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue a new access token")
    public RefreshResponse refresh(@Valid @RequestBody RefreshRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        RefreshResult result = refreshTokenUseCase.execute(request.refreshToken(), requestId);
        return new RefreshResponse(result.accessToken(), result.refreshToken(), result.tokenType(), result.expiresIn());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke a refresh token (idempotent, always 204 for a well-formed request)")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        logoutUseCase.execute(request.refreshToken(), requestId);
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 120) String fullName) {}

    public record LoginRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 128) String password) {}

    public record RefreshRequest(@NotBlank @Size(max = 256) String refreshToken) {}

    public record UserSummary(UUID id, String email, String fullName, String role) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            long expiresIn,
            UserSummary user,
            UUID walletId) {

        static AuthResponse from(AuthResult result) {
            return new AuthResponse(
                    result.accessToken(),
                    result.refreshToken(),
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

    public record RefreshResponse(String accessToken, String refreshToken, String tokenType, long expiresIn) {}
}
