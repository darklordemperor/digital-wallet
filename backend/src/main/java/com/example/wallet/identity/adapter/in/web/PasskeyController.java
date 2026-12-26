package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.usecase.AuthResult;
import com.example.wallet.identity.application.usecase.ManagePasskeysUseCase;
import com.example.wallet.identity.application.usecase.PasskeyLoginUseCase;
import com.example.wallet.identity.application.usecase.PasskeyOptions;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Each operation has two steps: get the options with a fresh challenge, then send what the device signed. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Passkeys", description = "Sign in without a password (WebAuthn)")
public class PasskeyController {

    private final ManagePasskeysUseCase managePasskeys;
    private final PasskeyLoginUseCase passkeyLogin;
    private final RefreshTokenCookie refreshTokenCookie;
    private final JsonMapper jsonMapper;

    public PasskeyController(
            ManagePasskeysUseCase managePasskeys,
            PasskeyLoginUseCase passkeyLogin,
            RefreshTokenCookie refreshTokenCookie,
            JsonMapper jsonMapper) {
        this.managePasskeys = managePasskeys;
        this.passkeyLogin = passkeyLogin;
        this.refreshTokenCookie = refreshTokenCookie;
        this.jsonMapper = jsonMapper;
    }

    @PostMapping("/auth/passkey/options")
    @SecurityRequirements
    @Operation(summary = "Start signing in with a passkey")
    public PasskeyOptions.Request loginOptions() {
        return passkeyLogin.start();
    }

    @PostMapping("/auth/passkey")
    @SecurityRequirements
    @Operation(summary = "Sign in with the answer of the device; also replaces the 2FA code")
    public AuthController.AuthResponse login(
            @Valid @RequestBody PasskeyLoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthResult result = passkeyLogin.finish(
                jsonMapper.writeValueAsString(request.credential()), httpRequest.getHeader(HttpHeaders.USER_AGENT));
        refreshTokenCookie.write(result.refreshToken(), httpRequest, httpResponse);
        return AuthController.AuthResponse.from(result);
    }

    @GetMapping("/me/passkeys")
    @Operation(summary = "The passkeys of the signed-in user")
    public List<ManagePasskeysUseCase.PasskeyView> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return managePasskeys.list(user.userId());
    }

    @PostMapping("/me/passkeys/options")
    @Operation(summary = "Start adding a passkey (needs the password)")
    public PasskeyOptions.Creation creationOptions(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody PasskeyOptionsRequest request) {
        return managePasskeys.start(user.userId(), request.password());
    }

    @PostMapping("/me/passkeys")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Add the passkey that the device made")
    public void add(@AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody AddPasskeyRequest request) {
        managePasskeys.finish(
                user.userId(), jsonMapper.writeValueAsString(request.credential()), request.name(), requestId());
    }

    @DeleteMapping("/me/passkeys/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a passkey")
    public void remove(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        managePasskeys.remove(user.userId(), id, requestId());
    }

    /** {@code credential}: the PublicKeyCredential of the browser as JSON, as the WebAuthn standard defines it. */
    public record PasskeyLoginRequest(@NotEmpty Map<String, Object> credential) {}

    public record PasskeyOptionsRequest(
            @NotBlank @Size(max = 128) String password) {}

    public record AddPasskeyRequest(
            @NotBlank @Size(max = 80) String name, @NotEmpty Map<String, Object> credential) {}

    private static String requestId() {
        return MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
    }
}
