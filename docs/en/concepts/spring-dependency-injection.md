# Spring constructor injection

**English** · [ภาษาไทย](../../th/concepts/spring-dependency-injection.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## Who gives a controller the services it needs?

A transfer needs several collaborators. Spring resolves the constructor parameters when it creates the controller. This makes the required objects visible in one place and lets a test pass in its own implementations.

```mermaid
flowchart TD
    N0["Spring context"] --> N1["Transfer use case"] --> N2["Controller constructor"]
    N0 --> N3["Recipient directory"] --> N2
    N0 --> N4["OTP and receipt services"] --> N2 --> N5["Ready controller"]
```

## How the wallet implements it

[TransferController.java · L50–59](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L50-L59)

```java
public TransferController(
        TransferUseCase transferUseCase,
        RecipientDirectory recipientDirectory,
        TransferOtpService transferOtpService,
        GetTransferReceiptUseCase getTransferReceiptUseCase) {
    this.getTransferReceiptUseCase = getTransferReceiptUseCase;
    this.transferOtpService = transferOtpService;
    this.transferUseCase = transferUseCase;
    this.recipientDirectory = recipientDirectory;
}
```

The controller has a single constructor. Spring can use it without `@Autowired`. The controller keeps references for later requests. It does not build a database adapter every time someone presses Send.

[LedgerPostingService.java · L23–29](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L23-L29)

```java
private final WalletRepository walletRepository;
private final LedgerEntryRepository ledgerEntryRepository;

public LedgerPostingService(WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
    this.walletRepository = walletRepository;
    this.ledgerEntryRepository = ledgerEntryRepository;
}
```

The ledger service uses the same pattern with two repository interfaces. Spring supplies matching beans. The service can focus on updating balances and recording entries while the adapters own SQL.

## What to check

Compare the constructor with the setup in [`LedgerPostingServiceTest`](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java). A direct Java unit test exercises the method body. Calling the Spring-managed service also applies [transaction rules](transaction-propagation.md).

---

Previous · [Spring Boot startup and component scanning](spring-boot.md) · Next · [Bean factories and configuration](spring-beans.md)
