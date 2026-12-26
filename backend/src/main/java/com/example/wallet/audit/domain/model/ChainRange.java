package com.example.wallet.audit.domain.model;

/** Positions of the audit chain without a gap. {@code lastHash}: hex of the hash of the last row. */
public record ChainRange(long first, long last, String lastHash) {}
