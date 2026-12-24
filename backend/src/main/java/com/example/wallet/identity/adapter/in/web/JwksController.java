package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.port.out.TokenService;
import io.swagger.v3.oas.annotations.Hidden;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public keys for services that check access tokens themselves. Not part of the API for browsers. */
@Hidden
@RestController
public class JwksController {

    private final TokenService tokenService;

    public JwksController(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> keys() {
        return tokenService.publicKeySet();
    }
}
