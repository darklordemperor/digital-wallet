# Saga: a transfer to another bank

**English** · [ภาษาไทย](../../th/concepts/saga.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payment policies and automation

## What happens to the money if the other bank does not answer?

No transaction spans two banks. The wallet takes the money in one transaction and asks the other bank afterwards, as often as needed. A later step cannot roll back an earlier one, so it needs a step that makes up for it: the refund.

```mermaid
flowchart TD
    N0["Money leaves the wallet"] --> N1["ask the other bank"]
    N1 --> N2["paid"] --> N3["completed"]
    N1 --> N4["refused"] --> N5["refund"]
    N1 --> N6["no answer"] --> N7["ask again, later ask to cancel"]
```

## How the wallet implements it

[SettleBankTransfersUseCase.java · L121–140](../../../backend/src/main/java/com/example/wallet/interbank/application/usecase/SettleBankTransfersUseCase.java#L121-L140)

```java
private void settle(BankTransfer transfer) {
    try {
        boolean givingUp = Instant.now(clock).isAfter(transfer.createdAt().plus(giveUpAfter));
        Answer answer = givingUp
                ? otherBank.cancel(transfer.id())
                : otherBank.send(
                        new Order(transfer.id(), transfer.accountNumber(), transfer.amount(), transfer.note()));
        switch (answer.state()) {
            case COMPLETED -> complete(transfer);
            case REJECTED -> refund(transfer, answer.reason() == null ? "Refused" : answer.reason());
            case CANCELLED -> refund(transfer, "The other bank did not answer in time");
            default -> askAgainLater(transfer, answer.state().name());
        }
    } catch (NoAnswerException ex) {
        askAgainLater(transfer, ex.getMessage());
    } catch (RuntimeException ex) {
        // The lease runs out, and then somebody tries again.
        log.error("Bank transfer {} could not be worked on", transfer.id(), ex);
    }
}
```

Silence is not a refusal: the bank may have paid just before the line broke. After the time limit the wallet asks the bank to cancel, and refunds only when the bank confirms that it will not pay.

[CreateBankTransferUseCase.java · L112–124](../../../backend/src/main/java/com/example/wallet/interbank/application/usecase/CreateBankTransferUseCase.java#L112-L124)

```java
confirmation.authorizeOutgoing(userId, wallet.id(), account, amount, command.otpChallengeId(), command.otp());

BankTransfer transfer = repository.insert(new NewBankTransfer(
        wallet.id(), userId, key, requestHash, account.value(), display(account), amount, note));
ledgerPosting.postBankOut(wallet, amount, transfer.id());
auditTrail.record(new AuditLog(
        userId,
        "BANK_TRANSFER_CREATED",
        "BANK_TRANSFER",
        transfer.id(),
        command.requestId(),
        "{\"amount\":\"" + amount.toPlainString() + "\"}"));
return transfer;
```

The debit and the row with the open transfer are one transaction. If the backend stops right after it, another one finds the row and goes on.

## What to check

Start Compose and send money to accounts ending in 0001 to 0006; [the table](../../operations.md#transfers-to-another-bank) says what the simulated bank does. Stop the container other-bank in the middle. The transfer stays open, and ends by itself once the bank is back. Compare this with [the outbox](outbox.md), which solves the same problem for events.

---

Previous · [Canary releases](canary-release.md) · [Back to the payment story](../concepts.md)
