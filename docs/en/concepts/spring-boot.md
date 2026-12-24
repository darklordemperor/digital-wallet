# Spring Boot startup and component scanning

**English** · [ภาษาไทย](../../th/concepts/spring-boot.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## How does a Java process find the transfer endpoint?

When the wallet starts, Spring builds an application context, a registry of objects it manages. A managed object is called a bean. The application class sits above the feature packages so Spring can discover their components.

```mermaid
flowchart TD
    N0["Java main"] --> N1["Spring application context"] --> N2["Scan wallet packages"] --> N3["Transfer controller"] --> N4["Register transfer routes"]
    N1 --> N5["Configure web infrastructure"] --> N4
```

## How the wallet implements it

[DigitalWalletBackendApplication.java · L6–12](../../../backend/src/main/java/com/example/wallet/DigitalWalletBackendApplication.java#L6-L12)

```java
@SpringBootApplication
public class DigitalWalletBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(DigitalWalletBackendApplication.class, args);
    }
}
```

`SpringApplication`.run starts the context. `@SpringBootApplication` enables configuration, component scanning and auto-configuration. Here the default scan starts at com.example.wallet. Boot can configure infrastructure from dependencies and settings while the project supplies its own business classes.

[TransferController.java · L39–46](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L39-L46)

```java
@RestController
@RequestMapping("/api/v1/transfers")
@Validated
@Tag(name = "Transfers", description = "Concurrency-safe peer-to-peer wallet transfers")
public class TransferController {

    private final TransferUseCase transferUseCase;
    private final RecipientDirectory recipientDirectory;
```

The controller sits below that package in transfer.adapter.in.web. `@RestController` makes it discoverable and tells MVC to write return values to HTTP responses. The class mapping supplies a shared path for its methods.

## What to check

Compare the package declarations in both files. Follow the [POST mapping](spring-mvc.md) to see how the class path becomes a specific operation. The notification service has a separate startup context.

---

Previous · [Accessible autocomplete and keyboard input](combobox.md) · Next · [Spring constructor injection](spring-dependency-injection.md)
