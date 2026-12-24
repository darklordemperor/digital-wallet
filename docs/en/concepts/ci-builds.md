# Build jobs and dependency caches

**English** · [ภาษาไทย](../../th/concepts/ci-builds.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Continuous integration

## Why do backend and frontend checks run in different jobs?

The applications use different toolchains. Each job prepares the runtime and dependencies needed for its own build. Reusing downloaded packages can reduce setup time without reusing a previous test result.

```mermaid
flowchart TD
    N0["Checkout"] --> N1["JDK 21 and Maven cache"] --> N2["Java verify"]
    N0 --> N3["Node 24 and npm cache"] --> N4["Clean install"] --> N5["Frontend checks and build"]
```

## How the wallet implements it

[backend-ci.yml · L28–33](../../../.github/workflows/backend-ci.yml#L28-L33)

```yaml
- name: Set up JDK 21
  uses: actions/setup-java@v4
  with:
    distribution: temurin
    java-version: "21"
    cache: maven
```

The Java job requests Temurin 21 and Maven caching. It then runs the repository wrapper for formatting, tests and reports. [Notification CI](../../../.github/workflows/notification-ci.yml#L35-L39) runs its own verification against the separate application.

[frontend-ci.yml · L26–34](../../../.github/workflows/frontend-ci.yml#L26-L34)

```yaml
- name: Set up Node.js
  uses: actions/setup-node@v4
  with:
    node-version: "24"
    cache: npm
    cache-dependency-path: frontend/package-lock.json

- name: Install dependencies
  run: npm ci --ignore-scripts
```

The Node job uses the frontend lockfile to identify the dependency cache. It still runs npm ci with lifecycle scripts disabled during installation. The workflow explicitly invokes the [quality checks and build](../../../.github/workflows/frontend-ci.yml#L36-L48) afterward.

## What to check

When troubleshooting, distinguish a dependency installation failure from a failing assertion. A cache hit only indicates that cached data was restored. It cannot replace the lockfile, compiler or test run.

---

Previous · [GitHub Actions and path filters](github-actions.md) · Next · [CI reports and failure artifacts](ci-artifacts.md)
