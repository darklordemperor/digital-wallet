package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.usecase.ChangePasswordUseCase;
import com.example.wallet.identity.application.usecase.ManageMfaUseCase;
import com.example.wallet.identity.application.usecase.ManageProfileUseCase;
import com.example.wallet.identity.application.usecase.ManageSessionsUseCase;
import com.example.wallet.identity.application.usecase.VerifyEmailUseCase;
import com.example.wallet.identity.domain.model.UserProfile;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Account", description = "Settings of the signed-in user")
public class AccountController {

    private final ChangePasswordUseCase changePasswordUseCase;
    private final ManageMfaUseCase manageMfaUseCase;
    private final ManageProfileUseCase manageProfileUseCase;
    private final ManageSessionsUseCase manageSessionsUseCase;
    private final VerifyEmailUseCase verifyEmailUseCase;

    public AccountController(
            ChangePasswordUseCase changePasswordUseCase,
            ManageMfaUseCase manageMfaUseCase,
            ManageProfileUseCase manageProfileUseCase,
            ManageSessionsUseCase manageSessionsUseCase,
            VerifyEmailUseCase verifyEmailUseCase) {
        this.verifyEmailUseCase = verifyEmailUseCase;
        this.manageSessionsUseCase = manageSessionsUseCase;
        this.manageMfaUseCase = manageMfaUseCase;
        this.manageProfileUseCase = manageProfileUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
    }

    @GetMapping("/profile")
    @Operation(summary = "Get the signed-in user's profile")
    public UserProfile getProfile(@AuthenticationPrincipal AuthenticatedUser user) {
        return manageProfileUseCase.get(user.userId());
    }

    @PutMapping("/profile")
    @Operation(summary = "Update the signed-in user's name, nickname, and profile image")
    public UserProfile updateProfile(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return manageProfileUseCase.update(
                user.userId(),
                request.firstName(),
                request.lastName(),
                request.nickname(),
                request.avatarUrl(),
                requestId());
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change password and sign out every session (all refresh tokens are revoked)")
    public void changePassword(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody ChangePasswordRequest request) {
        changePasswordUseCase.execute(user.userId(), request.currentPassword(), request.newPassword(), requestId());
    }

    @PostMapping("/email/verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Send the link that confirms the email address again (at most one a minute)")
    public void sendVerification(@AuthenticationPrincipal AuthenticatedUser user) {
        verifyEmailUseCase.sendLink(user.userId());
    }

    @GetMapping("/sessions")
    @Operation(summary = "The devices the user is signed in on, the last active one first")
    public List<ManageSessionsUseCase.Session> sessions(@AuthenticationPrincipal AuthenticatedUser user) {
        return manageSessionsUseCase.list(user);
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sign one device out")
    public void endSession(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        manageSessionsUseCase.end(user, id, requestId());
    }

    @DeleteMapping("/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sign out every device except the one that asks")
    public void endOtherSessions(@AuthenticationPrincipal AuthenticatedUser user) {
        manageSessionsUseCase.endOthers(user, requestId());
    }

    @GetMapping("/2fa")
    @Operation(summary = "Two-factor authentication status")
    public ManageMfaUseCase.Status mfaStatus(@AuthenticationPrincipal AuthenticatedUser user) {
        return manageMfaUseCase.status(user.userId());
    }

    @PostMapping("/2fa/setup")
    @Operation(summary = "Start 2FA set-up: returns a new secret and otpauth URI (show as QR code)")
    public ManageMfaUseCase.Setup mfaSetup(@AuthenticationPrincipal AuthenticatedUser user) {
        return manageMfaUseCase.setup(user.userId());
    }

    @PostMapping("/2fa/enable")
    @Operation(summary = "Confirm set-up with a code; returns 10 single-use recovery codes, shown only once")
    public RecoveryCodesResponse mfaEnable(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody MfaCodeRequest request) {
        return new RecoveryCodesResponse(manageMfaUseCase.enable(user.userId(), request.code(), requestId()));
    }

    @PostMapping("/2fa/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Turn 2FA off (needs the password and a current or recovery code)")
    public void mfaDisable(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody MfaDisableRequest request) {
        manageMfaUseCase.disable(user.userId(), request.password(), request.code(), requestId());
    }

    public record MfaCodeRequest(@NotBlank @Size(max = 16) String code) {}

    public record MfaDisableRequest(
            @NotBlank @Size(max = 128) String password,
            @NotBlank @Size(max = 16) String code) {}

    public record RecoveryCodesResponse(List<String> recoveryCodes) {}

    private static String requestId() {
        return MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 80) String firstName,
            @Size(max = 80) String lastName,
            @Size(max = 60) String nickname,
            @Size(max = 150_000) String avatarUrl) {}

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 128) String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {}
}
