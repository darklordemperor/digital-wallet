package com.example.wallet.audit.application.port.out;

import java.nio.file.Path;
import java.time.Instant;

/** Object storage for old months. If it cannot be reached, both methods throw a {@code DataAccessException}. */
public interface AuditArchiveStore {

    /** Stores the file; nobody can change or delete it before {@code retainUntil}. */
    void put(String key, Path file, Instant retainUntil);

    /** Copies the file to {@code target}. Returns false if there is no such file. */
    boolean get(String key, Path target);
}
