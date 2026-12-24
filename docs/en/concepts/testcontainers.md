# Testcontainers and Spring service connections

**English** · [ภาษาไทย](../../th/concepts/testcontainers.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Java testing

## Where do tests get their own database and message broker?

The wallet uses PostgreSQL row locks and Kafka events. For integration tests, Spring can start real instances in disposable Docker containers and connect the application to those test services. A developer’s seeded wallet database is unnecessary for this fixture.

```mermaid
flowchart TD
    N0["JUnit starts Spring context"] --> N1["Import container configuration"]
    N1 --> N2["PostgreSQL 18"]
    N1 --> N3["Kafka 3.9.2"]
    N2 --> N4["Spring service connections"]
    N3 --> N4 --> N5["Exercise application"]
```

## How the wallet implements it

[TestcontainersConfiguration.java · L10–26](../../../backend/src/test/java/com/example/wallet/TestcontainersConfiguration.java#L10-L26)

```java
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        // JVM image: the native one sometimes segfaults on start, which failed CI runs. 3.9.0 (docker-compose.yml)
        // rejects the listener address that Testcontainers sets.
        return new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.2"));
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));
    }
}
```

Each bean describes a container. ServiceConnection lets Spring derive the connection details when Docker assigns ports. The backend test fixture deliberately uses Kafka 3.9.2. Its comment explains the compatibility issue with the Compose version.

[TransferIntegrationTest.java · L36–48](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L36-L48)

```java
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TransferIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;
```

TransferIntegrationTest imports that configuration, starts the application context and obtains both the HTTP test client and JdbcClient. The test can submit an operation through the web layer and inspect the resulting database state.

## What to check

With Docker running, execute `.\mvnw.cmd "-Dtest=TransferIntegrationTest" test` from `backend/`. If setup fails before the first assertion, inspect container startup and connection logs first. A shared Spring context can serve several test methods.

---

Previous · [Mockito and repository doubles](mockito.md) · Next · [Spring Boot and MockMvc integration tests](mockmvc.md)
