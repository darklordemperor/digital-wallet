package com.example.wallet.identity.api;

import java.util.UUID;

/** What other modules may know about a user. The password hash and role stay inside {@code identity}. */
public record UserAccount(UUID id, String email, String fullName) {}
