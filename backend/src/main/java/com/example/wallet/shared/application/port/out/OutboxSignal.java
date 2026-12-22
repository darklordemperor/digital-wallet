package com.example.wallet.shared.application.port.out;

/** Told about every new outbox row, so that it can be published as soon as the current transaction commits. */
@FunctionalInterface
public interface OutboxSignal {

    void eventWritten();
}
