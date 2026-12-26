# JaCoCo and LCOV coverage

**English** · [ภาษาไทย](../../th/concepts/coverage.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Quality and coverage

## Which parts of the application did the tests exercise?

Coverage records execution. For example, a test could run the limit calculation while never checking the result. Coverage helps locate unvisited logic, while assertions decide whether the result was right.

```mermaid
flowchart TD
    N0["Java tests"] --> N1["JaCoCo agent"] --> N2["XML report"]
    N3["Angular tests"] --> N4["V8 coverage"] --> N5["LCOV report"]
    N2 --> N6["Sonar analysis"]
    N5 --> N6
```

## How the wallet implements it

[pom.xml · L308–325](../../../backend/pom.xml#L308-L325)

```xml
<groupId>org.jacoco</groupId>
<artifactId>jacoco-maven-plugin</artifactId>
<version>${jacoco.version}</version>
<executions>
	<execution>
		<id>prepare-agent</id>
		<goals>
			<goal>prepare-agent</goal>
		</goals>
	</execution>
	<execution>
		<id>report</id>
		<phase>test</phase>
		<goals>
			<goal>report</goal>
		</goals>
	</execution>
</executions>
```

The Maven configuration attaches the JaCoCo agent and generates the report in the test phase. Both Spring applications produce their own reports during the Sonar workflow. A report produced by a filtered run describes only that run’s available execution data.

[sonar-project.properties · L12–16](../../../sonar-project.properties#L12-L16)

```properties
sonar.java.binaries=backend/target/classes,notification-service/target/classes
sonar.java.source=21
sonar.coverage.jacoco.xmlReportPaths=backend/target/site/jacoco/jacoco.xml,notification-service/target/site/jacoco/jacoco.xml
# Written by `npm run test:coverage` in frontend/.
sonar.javascript.lcov.reportPaths=frontend/coverage/frontend/lcov.info
```

Sonar receives two JaCoCo XML paths and the Angular LCOV path. The [frontend coverage command](../../../frontend/package.json#L9-L10) writes LCOV and prints a summary. A line can execute while a branch on that line remains untested.

## What to check

Open the Java HTML report under `target/site/jacoco/` after a full verify, or run `npm run test:coverage` in `frontend/`. These report settings do not define an overall coverage pass percentage. Compare [mutation testing](mutation-testing.md).

---

Previous · [Formatting and static checks](style-checks.md) · Next · [PIT mutation testing](mutation-testing.md)
