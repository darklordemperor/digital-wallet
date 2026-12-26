# Formatting and static checks

**English** · [ภาษาไทย](../../th/concepts/style-checks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Quality and coverage

## Why can CI reject a payment change when every test passes?

Formatting and static checks enforce repository conventions without executing the money flow. Spotless checks how Java files are written. Checkstyle evaluates configured source rules. Angular has its own ESLint and Prettier checks.

```mermaid
flowchart TD
    N0["Java changes"] --> N1["Spotless check"] --> N2["Checkstyle"] --> N3["Java tests"]
    N4["Angular changes"] --> N5["ESLint"] --> N6["Prettier check"] --> N7["Contract and unit tests"]
```

## How the wallet implements it

[pom.xml · L274–284](../../../backend/pom.xml#L274-L284)

```xml
<groupId>com.diffplug.spotless</groupId>
<artifactId>spotless-maven-plugin</artifactId>
<version>${spotless.version}</version>
<configuration>
	<java>
		<palantirJavaFormat/>
		<removeUnusedImports/>
		<trimTrailingWhitespace/>
		<endWithNewline/>
	</java>
</configuration>
```

The Java formatter uses Palantir formatting, removes unused imports and normalizes whitespace. CI uses the check goal. Applying a formatter locally changes files, so review its output separately from the functional change.

[checkstyle.xml · L17–24](../../../backend/config/checkstyle/checkstyle.xml#L17-L24)

```xml
<module name="LineLength">
    <property name="max" value="120"/>
    <property name="ignorePattern" value="^package.*|^import.*|a href|href|http://|https://|ftp://"/>
</module>

<module name="TreeWalker">
    <module name="AvoidStarImport"/>
    <module name="UnusedImports"/>
```

The Checkstyle configuration defines a line-length rule with exceptions and checks imports through the syntax tree. The compiler can accept a file that violates one of these conventions.

## What to check

See [the backend check](../../../.github/workflows/backend-ci.yml#L35-L39) and [the frontend check](../../../.github/workflows/frontend-ci.yml#L36-L42). From the corresponding directory run `.\mvnw.cmd spotless:check checkstyle:check` or `npm run lint` and `npm run format:check`.

---

Previous · [k6 load testing](k6.md) · Next · [JaCoCo and LCOV coverage](coverage.md)
