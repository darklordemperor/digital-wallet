# Scheduled payments and worker coordination

**English** · [ภาษาไทย](../../th/concepts/scheduled-transfers.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payment policies and automation

## What if two backend instances notice the same due payment?

A scheduled instruction can produce many payments over time. The scheduler must distinguish this morning’s occurrence from the next one while allowing several workers to look for due schedules.

```mermaid
flowchart TD
    N0["Two workers find same ID"] --> N1["Try to lock due schedule"]
    N1 --> N2["Already locked"] --> N3["Skip this row"]
    N1 --> N4["Acquired"] --> N5["Execute occurrence"] --> N6["Advance schedule"] --> N7["Commit together"]
```

## How the wallet implements it

[JdbcScheduledTransferRepository.java · L124–135](../../../backend/src/main/java/com/example/wallet/scheduling/adapter/out/persistence/JdbcScheduledTransferRepository.java#L124-L135)

```java
public Optional<ScheduledTransfer> lockIfDue(UUID id, Instant now) {
    return jdbcClient
            .sql("SELECT " + COLUMNS + """
                     FROM scheduling.scheduled_transfers
                    WHERE id = :id AND status = 'ACTIVE' AND next_run_at <= :now
                    FOR UPDATE SKIP LOCKED
                    """)
            .param("id", id)
            .param("now", utc(now))
            .query(this::map)
            .optional();
}
```

The repository checks the ID, active state and due time again while taking the lock. SKIP LOCKED lets another worker move on when the row is busy. The earlier candidate list alone does not grant ownership.

[RunDueScheduledTransfersUseCase.java · L99–116](../../../backend/src/main/java/com/example/wallet/scheduling/application/usecase/RunDueScheduledTransfersUseCase.java#L99-L116)

```java
        Instant occurrence = s.nextRunAt();
        transferExecution.execute(
                s.ownerUserId(),
                idempotencyKey(s, occurrence),
                s.recipient(),
                s.amount(),
                s.note(),
                "sched-" + s.id());
        advance(s, now, s.runCount() + 1, null);
        return Outcome.SUCCEEDED;
    });
    return outcome == null ? Outcome.SKIPPED : outcome;
} catch (DomainException rejected) {
    return recordFailure(id, now, rejected.getCode());
} catch (RuntimeException ex) {
    log.error("Scheduled transfer {} hit an infrastructure error; will retry next tick", id, ex);
    return Outcome.SKIPPED;
}
```

The transfer key depends on the schedule and occurrence. A successful payment advances the schedule in the same transaction. A domain rejection goes to failure recording. An infrastructure exception leaves the occurrence available for a later attempt.

## What to check

Compare [the scheduler’s failure policy](../../../backend/src/main/java/com/example/wallet/scheduling/application/usecase/RunDueScheduledTransfersUseCase.java#L22-L33) with [ordinary wallet row locks](row-locks.md). A worker can skip a busy task. A payment that needs a specific balance must acquire the corresponding wallet lock.

---

Previous · [Post-transfer risk alerts](risk-alerts.md) · Next · [JUnit and boundary tests](junit.md)
