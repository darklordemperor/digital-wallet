# Bean factories and configuration

**English** · [ภาษาไทย](../../th/concepts/spring-beans.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## How can Spring supply a clock from the Java standard library?

Error responses need timestamps. Instead of asking every handler to choose a time source, the application registers a Clock. This also gives tests a way to supply a predictable time.

```mermaid
flowchart TD
    N0["Clock configuration"] --> N1["UTC clock bean"] --> N2["Exception handler"]
    N3["Test clock"] --> N4["Handler in a unit test"]
```

## How the wallet implements it

[ClockConfig.java · L7–14](../../../backend/src/main/java/com/example/wallet/config/ClockConfig.java#L7-L14)

```java
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
```

`@Configuration` groups bean definitions. `@Bean` registers the return value of this method. With the default singleton scope, consumers in this application context share the managed clock. UTC chooses a zone and the clock still advances.

[GlobalExceptionHandler.java · L68–72](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L68-L72)

```java
private final Clock clock;

public GlobalExceptionHandler(Clock clock) {
    this.clock = clock;
}
```

The exception handler declares a Clock dependency. It does not need to know the configuration class or call its factory method. This is useful for library types that cannot be annotated in this repository.

## What to check

Find the clock in [the handler test](../../../backend/src/test/java/com/example/wallet/config/web/GlobalExceptionHandlerTest.java) and compare it with Clock.systemUTC(). This test supplies the same advancing UTC clock directly. A test needing a specific instant could pass a fixed clock instead.

---

Previous · [Spring constructor injection](spring-dependency-injection.md) · Next · [Bean lifecycle and shutdown](bean-lifecycle.md)
