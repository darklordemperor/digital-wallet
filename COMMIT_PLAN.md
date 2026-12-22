# Digital Wallet commit plan

**Planning snapshot • 2026-12-22 • 467 paths • 32 proposed commits • 8 sections**

> **Execution record — 2026-12-22**
> The 32 local commits include both original review holds and this plan. The checkboxes in the manifest record commit creation. They do not certify every proposed check. The instructions and fingerprints below preserve the original pre-commit snapshot. The snapshot script intentionally stops on the new HEAD. See [verification results](PROGRESS.md#local-commit-and-ci-review-2026-12-22) for the backend image scan failure and outstanding gates.

## Execution notes

- The main file owner stayed the same across the series. Shared files were split where needed for dependencies. A few related changes moved together. C14 included the axe dependency with the frontend dependency update, C17 added test providers, C18 activated state and draft cleanup, and C22 completed the Angular workspace configuration. The Compose cache setting landed with C10. The monitoring verification script landed as a complete file in C27.
- The first 15 candidate trees passed Spotless check, Checkstyle and test compilation. Angular application and test TypeScript checks passed on C14, C16, C20, C17, C19, C21, C18, C22 and C23. Unit tests were also run on C14, C17, C19, C21 and C18. These intermediate Angular checks reused installed dependencies. Full integration checks were run on the combined application.
- To review the complete series locally, run `git log --reverse --oneline 67b302f..HEAD` and `git diff --no-renames --stat 67b302f HEAD`. Rename detection otherwise counts some of the 14 deletions together with their replacements.

## Original plan

Branch `codex/observability-stack` at `67b302fb293985ea5d9523534492e9f7c081478d`. The index was empty. This document is a review aid. No staging, commits, branch changes, restores or pushes are authorized by this plan.

[Execution order](#execution-order) · [Verification guide](#verification-guide) · [Shared files](#split-guide-for-shared-paths) · [Moves](#relocation-checklist) · [Manifest](#commit-manifest) · [Snapshot check](#snapshot-check)

## Scope and decisions

| Git state | Paths | Treatment |
| --- | ---: | --- |
| Modified | 109 | Review the diff against the recorded base. Partition shared files as indicated below. |
| Deleted | 14 | All have same-name replacement candidates. Verify call sites and behavior before removing old paths. |
| Untracked | 344 | Review the whole file. This includes generated contracts, tests, translations and two conditional paths. |
| **Total** | **467** | Each path has one manifest row. This new plan is outside the baseline. |

A fresh status should show **468 paths** while this plan is the only addition. The primary allocation is **465 proposed paths plus two review holds**. Both holds have a candidate owner, C32, so neither disappears from the inventory.

- **HOLD** `.claude/launch.json` is local launch configuration. Review portability, executable commands, absolute paths, environment values and team relevance. Leave local unless explicitly selected.
- **HOLD** `STEP_15_HANDOFF.md` is a historical working handoff. Check local paths and stale instructions. If omitted, adjust the relative reference in `PROGRESS.md` before publishing C32.
- `COMMIT_PLAN.md` itself is optional in C32 only after a separate decision. Count it separately. Leave existing user changes in place even if excluded from a future commit.
- The previous observability commits in the reflog are reference material only. Do not replay them on top of the mixed working tree. Compare current hunks, especially Maven, security, Compose, Grafana and nginx.
- Scan all new files for credentials, local identifiers and incidental generated data. Keep source contracts, generated API types and reviewed translation catalogs together with their producers. Keep dumps, private keys, caches and test output out of the proposed history.
- Scope is the current working copy. Do not add unfinished roadmap features such as cookie migration or PII encryption to make an older checklist look complete.

## Execution order

Use **Run**, not the numeric suffix of the ID, for execution. IDs preserve the earlier outline. Dependencies are prerequisites for the proposed slice, including review checkpoints. The sequence is deliberately conservative. C06 defines the exception used by C05. C20 supplies error helpers for C17. C19 and C21 prepare the providers needed by C18. A dash means the base is sufficient.

| Section | Scope | Commits | Paths |
| --- | --- | ---: | ---: |
| A | Ledger, retention, risk, audit and history | 5 | 42 |
| B | API resilience, recipient search and tracing | 4 | 36 |
| C | Summary cache, timing, batch and tests | 4 | 32 |
| D | HTTP and event contracts | 2 | 20 |
| E | Angular architecture, state, UI and localization | 8 | 286 |
| F | Logs, traces, dependency monitoring and alerts | 4 | 23 |
| G | Security, CI, operations and performance | 4 | 18 |
| H | Documentation and review holds | 1 | 10 |

| Run | ID | Section | Proposed subject | Requires | M | D | New | Total |
| ---: | --- | --- | --- | --- | ---: | ---: | ---: | ---: |
| 01 | [C01](#c01) | A | `feat(ledger): check double-entry invariants during reconciliation` | — | 7 | 0 | 0 | 7 |
| 02 | [C02](#c02) | A | `feat(cleanup): purge expired challenges and mock mail in batches` | [C01](#c01) | 0 | 0 | 7 | 7 |
| 03 | [C03](#c03) | A | `feat(risk): evaluate transfer risk from committed Kafka events` | [C01](#c01) | 5 | 0 | 2 | 7 |
| 04 | [C04](#c04) | A | `feat(audit): seal and verify the audit chain with V16` | [C01](#c01), [C02](#c02), [C03](#c03) | 2 | 0 | 11 | 13 |
| 05 | [C06](#c06) | B | `feat(api): standardize problem responses and database timeouts` | [C01](#c01), [C03](#c03), [C04](#c04) | 11 | 0 | 4 | 15 |
| 06 | [C05](#c05) | A | `feat(history): add cursor pagination to the transaction feed` | [C06](#c06) | 5 | 0 | 3 | 8 |
| 07 | [C07](#c07) | B | `feat(resilience): isolate Redis health and circuit-break the rate limiter` | [C06](#c06) | 3 | 0 | 2 | 5 |
| 08 | [C08](#c08) | B | `feat(recipients): search the authenticated user's saved recipients` | [C06](#c06) | 5 | 0 | 0 | 5 |
| 09 | [C09](#c09) | B | `feat(tracing): propagate HTTP and Kafka trace context through V17` | [C02](#c02), [C04](#c04), [C06](#c06), [C07](#c07) | 7 | 0 | 4 | 11 |
| 10 | [C10](#c10) | C | `feat(summary): cache Bangkok monthly summaries and support eviction` | [C04](#c04), [C06](#c06) | 1 | 0 | 8 | 9 |
| 11 | [C11](#c11) | C | `feat(metrics): time money operations with a Spring aspect` | [C01](#c01), [C03](#c03), [C09](#c09) | 2 | 0 | 3 | 5 |
| 12 | [C12](#c12) | C | `feat(statements): generate monthly statements with Spring Batch and V18` | [C05](#c05), [C09](#c09), [C10](#c10), [C11](#c11) | 0 | 0 | 12 | 12 |
| 13 | [C13](#c13) | C | `test(backend): exercise network failures and money policies` | [C07](#c07), [C09](#c09), [C11](#c11), [C12](#c12) | 2 | 0 | 4 | 6 |
| 14 | [C14](#c14) | D | `feat(contract): align OpenAPI, error codes and Angular DTO checks` | [C04](#c04), [C05](#c05), [C06](#c06), [C08](#c08), [C09](#c09), [C10](#c10), [C12](#c12) | 6 | 0 | 9 | 15 |
| 15 | [C15](#c15) | D | `test(events): validate completed and reversed transfer payloads` | [C03](#c03), [C09](#c09), [C11](#c11) | 0 | 0 | 5 | 5 |
| 16 | [C16](#c16) | E | `refactor(domain): introduce framework-independent Angular wallet contracts` | [C14](#c14) | 0 | 0 | 81 | 81 |
| 17 | [C20](#c20) | E | `feat(errors): add Angular problem handling and safe retry policies` | [C14](#c14), [C16](#c16) | 0 | 0 | 13 | 13 |
| 18 | [C17](#c17) | E | `refactor(data): bind repository adapters and Angular domain providers` | [C14](#c14), [C16](#c16), [C20](#c20) | 0 | 0 | 35 | 35 |
| 19 | [C19](#c19) | E | `feat(state): add session cleanup and NgRx wallet and history stores` | [C14](#c14), [C16](#c16), [C17](#c17), [C20](#c20) | 2 | 0 | 19 | 21 |
| 20 | [C21](#c21) | E | `feat(ui): prepare permissions, notifications and recipient controls` | [C17](#c17), [C19](#c19), [C20](#c20) | 0 | 0 | 31 | 31 |
| 21 | [C18](#c18) | E | `refactor(ui): switch routes and screens to facades and feature components` | [C16](#c16), [C17](#c17), [C19](#c19), [C20](#c20), [C21](#c21) | 32 | 14 | 42 | 88 |
| 22 | [C22](#c22) | E | `feat(i18n): build English and Thai bundles and route localized pages` | [C14](#c14), [C18](#c18), [C21](#c21) | 3 | 0 | 7 | 10 |
| 23 | [C23](#c23) | E | `test(frontend): enforce layer boundaries and accessible user flows` | [C18](#c18), [C22](#c22) | 3 | 0 | 4 | 7 |
| 24 | [C24](#c24) | F | `feat(logging): collect container logs in Loki with Alloy` | [C09](#c09), [C22](#c22) | 3 | 0 | 5 | 8 |
| 25 | [C25](#c25) | F | `feat(tracing): link Grafana logs and Jaeger traces` | [C09](#c09), [C24](#c24) | 0 | 0 | 2 | 2 |
| 26 | [C26](#c26) | F | `feat(monitoring): add database, Kafka and Redis exporters` | [C07](#c07), [C24](#c24), [C25](#c25) | 0 | 0 | 9 | 9 |
| 27 | [C27](#c27) | F | `feat(alerts): validate wallet and dependency alert rules` | [C01](#c01), [C04](#c04), [C07](#c07), [C24](#c24), [C25](#c25), [C26](#c26) | 0 | 0 | 4 | 4 |
| 28 | [C28](#c28) | G | `ci(security): scan dependencies, containers and browser responses` | [C12](#c12), [C22](#c22), [C23](#c23) | 2 | 0 | 4 | 6 |
| 29 | [C29](#c29) | G | `ci(quality): align local verification, CI and mutation testing` | [C13](#c13), [C14](#c14), [C15](#c15), [C23](#c23), [C27](#c27), [C28](#c28) | 3 | 0 | 1 | 4 |
| 30 | [C30](#c30) | G | `chore(ops): add local startup and isolated backup restore checks` | [C11](#c11), [C12](#c12), [C24](#c24) | 1 | 0 | 4 | 5 |
| 31 | [C31](#c31) | G | `test(k6): cover OTP and idempotent transfer load scenarios` | [C03](#c03), [C06](#c06), [C12](#c12), [C30](#c30) | 2 | 0 | 1 | 3 |
| 32 | [C32](#c32) | H | `docs: explain architecture, schema, operations and transfer delivery` | [C14](#c14), [C15](#c15), [C23](#c23), [C27](#c27), [C29](#c29), [C30](#c30), [C31](#c31) | 2 | 0 | 8 | 10 |

## Verification guide

Use PowerShell from the repository root. These are **future checks**, not results. Test a clean copy containing only the base and proposed slices through the current row. Testing the complete 467-path working tree can hide a missing dependency. Use a disposable environment for installs, generated output, browser tests, containers and fault injection. Do not point restore, load or outage tests at the developer database. Stop on a nonzero exit or an unexpectedly empty test selection.

### Backend

Use JDK 21 and a working Docker engine for Testcontainers. Each backend block below includes the relevant changed test classes. Run the following full gate after backend slices, at migration boundaries and again on the final tree.

```powershell
Push-Location backend
try {
    .\mvnw.cmd spotless:check checkstyle:check verify
    if ($LASTEXITCODE) { throw 'Backend verification failed' }
} finally { Pop-Location }
```

Review ArchUnit, Surefire and JaCoCo output. Run the project formatting gate ` .\mvnw.cmd spotless:apply checkstyle:check verify` in the disposable copy before handoff and inspect any formatter changes. For C02, C04, C09 and C12, validate both an empty schema and an upgrade from the prior migration on isolated PostgreSQL 18. Check Flyway checksums and ensure the expected latest version is 15, 16, 17 or 18 respectively. Never rewrite V1–V14. Test upgrade data with existing transfers, null historical trace context and audit rows.

### Frontend

Use the npm version in `frontend/package.json`. Reinstall after any lockfile change. From C14 onward check the contract. After C22 regenerate catalogs in the disposable copy and compare the resulting XLF with the reviewed files.

```powershell
Push-Location frontend
try {
    npm.cmd ci
    if ($LASTEXITCODE) { throw 'Install failed' }
    foreach ($gate in 'lint','format:check','api:check') {
        npm.cmd run $gate
        if ($LASTEXITCODE) { throw "$gate failed" }
    }
    npm.cmd test -- --watch=false
    if ($LASTEXITCODE) { throw 'Angular tests failed' }
    npm.cmd run build
    if ($LASTEXITCODE) { throw 'Angular build failed' }
} finally { Pop-Location }
```

Run Playwright against a disposable running stack. The default dev URL is port 4200. For the localized nginx build use `$env:PLAYWRIGHT_BASE_URL='http://localhost:8088'` in a dedicated shell. Confirm browser binaries are installed. Check that critical scenarios ran rather than being skipped for lack of test users.

### Infrastructure and final integration

Inspect required environment variables and the [P0](docs/observability/p0.md) and [P1](docs/observability/p1.md) runbooks first. Avoid displaying resolved configuration with secrets. P1 needs its monitoring password file. The repository uses fixed Compose container names and ports, so a project name alone does not guarantee isolation. Use an isolated Docker environment. Keep trace and benchmark data synthetic.

```powershell
docker info --format '{{.ServerVersion}}'
$stack = @('-f','docker-compose.yml','-f','docker-compose.monitoring.yml','--profile','app','--profile','observability')
docker compose @stack config --quiet
```

C24 uses the base file only. C25 needs a new trace with export enabled. For C26–C27 start the P1 stack using the runbook and check the exporter dashboards and alert fixtures. After C32 run the full backend and frontend gates above and the repository runner below. Review runner side effects before use. It can start or stop services, install dependencies and run scans. External scanners may need downloads and credentials. Record blocked checks explicitly.

```powershell
.\scripts\verify-all.ps1 -CleanInstall -Security -DependencyCheck
```

Check that PIT, browser, dependency, image and ZAP checks actually ran. Consult repository CI and Sonar results only when available. No CI run, publication or push is implied by this plan.

## Split guide for shared paths

The manifest gives each original path exactly one **primary owner**. This table describes additional hunks and activation points. The owner count is not a claim that every line of a shared file belongs to one commit. Use the smallest coherent patch with its imports, constructors, config, tests and dependencies. Do not include a future migration or enable a rule whose file is absent.

| Shared path or unique filename | Split and review instructions |
| --- | --- |
| `backend/pom.xml` (C09) | C09 OTel starter and test support. C10 cache starter. C11 AspectJ. C12 Batch JDBC. C13 Toxiproxy. C15 JSON Schema validator. C28 compression overrides and security profile. C29 PIT properties and mutation profile. Recheck XML and dependency management at every edit. |
| `backend/src/main/resources/application.yml` (C06) | C02 cleanup. C04 audit chain. C06 Hikari and socket limits. C07 Redis timeout, breaker and health groups. C09 listener observation, tracing and OTLP. C10 cache. C12 batch and statements. C27 histogram settings. C29 test auth-rate override. Preserve parent YAML keys once. |
| `backend/src/test/resources/config/application.yml` (C04) | C04 disable the scheduled audit sealer. C12 disable statement scheduling. Keep each flag with the tests that need it. |
| `WalletMetrics.java` (C01) | C01 reconciliation signature and violation count. C04 audit-chain reporting. Check the adapter and consumers at both boundaries. |
| `MicrometerWalletMetrics.java` (C01) | C01 invariant gauges. C04 audit health, unsealed count and last verification gauges. |
| `AdminController.java` (C04) | C04 audit verification route and constructor. C10 cache eviction and injection. C14 metadata schema annotation. Rebuild the constructor at each step. |
| `TransferUseCase.java` (C03) | C03 remove synchronous risk work and its constructor dependency. C11 add timing annotations only. Check the transfer still locks before replay lookup. |
| `SecurityConfig.java` (C07) | C07 health endpoint matcher. C09 TraceIdResponseFilter.problemField. |
| `GlobalExceptionHandler.java` (C06) | C06 exception mapping and sanitized responses. C09 traceId from MDC. Keep message format and requestId stable. |
| `frontend/package.json` (C14) | C14 contract scripts and localize dependency. C19 NgRx packages. C22 localization scripts. C23 axe dependency. Install matching versions in the same slice as each consumer. |
| `frontend/package-lock.json` (C14) | Reconcile with package.json at C14, C19 and C23. Use the pinned npm version in isolation. Review each resolved dependency and compare the final lockfile with the original working copy. |
| `frontend/angular.json` (C22) | C14 localize initialization. C17 test providersFile. C22 localized build, extract, serve, optimization and locale settings. C23 lint configuration. Review CLI analytics metadata separately and exclude machine-specific consent or IDs. |
| `frontend/src/app/app.config.ts` (C18) | C17 providers, C19 store/effects, C20 interceptors and error handler, C21 locale support. Activate the final registration together in C18 once providers exist. Avoid registering duplicate HTTP clients. |
| `frontend/src/app/core/auth/auth.service.ts` (C19) | C19 role signal and silent logout. Coordinate SessionCleanupService with C18 draft registration. Keep old cleanup until the corresponding replacements work. Split the auth spec on the same boundary. |
| `frontend/src/app/core/auth/auth.service.spec.ts` (C19) | C19 role and session tests. Move assertions that require migrated draft cleanup into C18 with the auth implementation. |
| `frontend/src/styles.scss` (C22) | C22 protect phone layouts against calendar overflow. Verify in C23 browser runs across both production locales. |
| `frontend/nginx.conf` (C22) | C22 localized fallback, font and CSP behavior. C24 JSON access_log and request/trace fields. Validate the final nginx configuration in the built image. |
| `docker-compose.yml` (C24) | C24 Loki, Alloy and volumes. C25 Jaeger and OTLP variables. C27 alerts mount. C29 auth rate test variable. Review service dependencies and port defaults each time. |
| `infra/prometheus/prometheus.yml` (C24) | C24 Loki and backend jobs. C26 overlay jobs glob. C27 rule imports and alerts. Match actual mounts and avoid references to missing files. |
| `infra/grafana/dashboards/digital-wallet.json` (C24) | C24 core monitoring changes. C25 trace links if present. C27 any alert-related panels. Validate JSON and provisioned data source UIDs. |
| `infra/grafana/provisioning/datasources/loki.yml` (C24) | C24 Loki endpoint. C25 derived fields linking to the Jaeger UID. Validate both directions in Explore. |
| `infra/grafana/dashboards/digital-wallet-logs.json` (C24) | C24 log panels and variables. C25 links that need Jaeger. Check query variables against actual service labels. |
| `scripts/verify-observability.ps1` (C27) | C25 base checks if referenced by P0. C26 exporter checks and C27 rule checks. If scripts cannot split cleanly, delay the runbook commands until the tool lands. |
| `docs/observability/p1.md` (C26) | C26 setup, monitoring role and exporter instructions. C27 fixtures, alerts and final verification examples. Coordinate with the verification script. |
| `PROGRESS.md` (C32) | C32 owns the historical working copy. If logging individual milestones later, partition only after verifying each result. Keep earlier uncommitted status clearly dated and do not predict commit hashes. |
| `README.md` (C32) | C32 final index, setup and architecture narrative. Link every diagram and runbook after it exists. Keep historical benchmark and local test results qualified. |

## Relocation checklist

All paths below are relative to `frontend/src/app/`. These are replacement candidates matched by filename, not guaranteed Git renames. Compare responsibilities, imports, tests and DI tokens before retiring old callers in C18. Earlier additions may coexist temporarily.

| Old path (C18 deletion) | Replacement | Introduced in |
| --- | --- | --- |
| `core/layout/app-shell.component.ts` | `layout/app-shell.component.ts` | C18 |
| `core/services/account-api.service.ts` | `core/api/account-api.service.ts` | C17 |
| `core/services/admin-api.service.ts` | `core/api/admin-api.service.ts` | C17 |
| `core/services/notification-api.service.ts` | `core/api/notification-api.service.ts` | C17 |
| `core/services/notification-stream.service.ts` | `core/notifications/notification-stream.service.ts` | C21 |
| `core/services/recipient-api.service.ts` | `core/api/recipient-api.service.ts` | C17 |
| `core/services/scheduled-transfer-api.service.ts` | `core/api/scheduled-transfer-api.service.ts` | C17 |
| `core/services/wallet-api.service.spec.ts` | `core/api/wallet-api.service.spec.ts` | C17 |
| `core/services/wallet-api.service.ts` | `core/api/wallet-api.service.ts` | C17 |
| `features/dashboard/card-topup-session.service.ts` | `features/dashboard/data-access/card-topup-session.service.ts` | C18 |
| `features/favorites/favorites.component.spec.ts` | `features/dashboard/favorites/favorites.component.spec.ts` | C18 |
| `features/favorites/favorites.component.ts` | `features/dashboard/favorites/favorites.component.ts` | C18 |
| `features/transfer/transfer-session.service.spec.ts` | `features/transfer/data-access/transfer-session.service.spec.ts` | C18 |
| `features/transfer/transfer-session.service.ts` | `features/transfer/data-access/transfer-session.service.ts` | C18 |

## Commit manifest

Every path is repository-relative and appears once in the ownership tables. M and D are unstaged tracked changes. ?? means untracked. Hashes are raw working-file SHA-256 prefixes, with a dash for deleted files. Shared rows require the split guide. The checkbox is for the future reviewer. Commands are focused checks, supplemented by the [full gates](#verification-guide).

### C01

- [x] **Run 01 · bdbfd14 · Section A · 7 paths** — `feat(ledger): check double-entry invariants during reconciliation`
- **Requires** —
- **Scope** — Extend the reconciliation port, SQL, report and metrics together. Test missing pairs, reversal consistency and total balances.
- **Acceptance** — Verify the debit and credit totals and the violation gauge agree. Keep the audit gauges for C04.

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=LedgerReconciliationIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C01 | M | `backend/src/main/java/com/example/wallet/adapter/out/metrics/MicrometerWalletMetrics.java` | 090b6d155f6b | Shared |
| C01 | M | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcReconciliationRepository.java` | e49c525714ca | Review |
| C01 | M | `backend/src/main/java/com/example/wallet/application/port/out/ReconciliationRepository.java` | 973648e4919d | Review |
| C01 | M | `backend/src/main/java/com/example/wallet/application/port/out/WalletMetrics.java` | 7f3e4c64063e | Shared |
| C01 | M | `backend/src/main/java/com/example/wallet/application/usecase/ReconcileLedgerUseCase.java` | 13cfbde676c0 | Review |
| C01 | M | `backend/src/main/java/com/example/wallet/domain/model/ReconciliationReport.java` | 12eb397dd675 | Review |
| C01 | M | `backend/src/test/java/com/example/wallet/LedgerReconciliationIntegrationTest.java` | 6a404af53220 | Test |

### C02

- [x] **Run 02 · dd9ea48 · Section A · 7 paths** — `feat(cleanup): purge expired challenges and mock mail in batches`
- **Requires** [C01](#c01)
- **Scope** — Ship V15 indexes with the cleanup port, JDBC adapter, use case, job and configuration.
- **Acceptance** — Check grace periods, batch limits and repeat execution. Valid codes and recent mail must survive.
- **Also review** — `backend/src/main/resources/application.yml` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=PurgeExpiredDataUseCaseTest,ExpiredDataCleanupIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C02 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/scheduling/ExpiredDataCleanupJob.java` | 073213e64f35 | Review |
| C02 | ?? | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcExpiredDataRepository.java` | 338ce8ab3c7d | Review |
| C02 | ?? | `backend/src/main/java/com/example/wallet/application/port/out/ExpiredDataRepository.java` | 1043d1d6c6a8 | Review |
| C02 | ?? | `backend/src/main/java/com/example/wallet/application/usecase/PurgeExpiredDataUseCase.java` | 72b2e1f18851 | Review |
| C02 | ?? | `backend/src/main/resources/db/migration/V15__cleanup_indexes.sql` | 02aba5a92362 | Migration |
| C02 | ?? | `backend/src/test/java/com/example/wallet/application/usecase/PurgeExpiredDataUseCaseTest.java` | 49ab6465f830 | Test |
| C02 | ?? | `backend/src/test/java/com/example/wallet/ExpiredDataCleanupIntegrationTest.java` | 073f04f2d477 | Test |

### C03

- [x] **Run 03 · 14d31e5 · Section A · 7 paths** — `feat(risk): evaluate transfer risk from committed Kafka events`
- **Requires** [C01](#c01)
- **Scope** — Move risk work out of TransferUseCase. Include the consumer group, repository changes and tests for replay and delayed processing.
- **Acceptance** — A duplicate event must not duplicate alerts. Check that the transfer still succeeds without a synchronous risk call. Keep timing annotations for C11.

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=RiskAlertUseCaseTest,RiskWebhookAndStatementIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C03 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/kafka/RiskAlertConsumer.java` | 73f9899111eb | Review |
| C03 | M | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcRiskAlertRepository.java` | da2c0c614298 | Review |
| C03 | M | `backend/src/main/java/com/example/wallet/application/port/out/RiskAlertRepository.java` | 675b5f946583 | Review |
| C03 | M | `backend/src/main/java/com/example/wallet/application/usecase/RiskAlertUseCase.java` | ed989775468c | Review |
| C03 | M | `backend/src/main/java/com/example/wallet/application/usecase/TransferUseCase.java` | 6e171a61433c | Shared |
| C03 | ?? | `backend/src/test/java/com/example/wallet/application/usecase/RiskAlertUseCaseTest.java` | 6326dd069783 | Test |
| C03 | M | `backend/src/test/java/com/example/wallet/RiskWebhookAndStatementIntegrationTest.java` | 887330ce41cb | Test |

### C04

- [x] **Run 04 · 7265376 · Section A · 13 paths** — `feat(audit): seal and verify the audit chain with V16`
- **Requires** [C01](#c01), [C02](#c02), [C03](#c03)
- **Scope** — Deliver V16, the HMAC adapter, sealer, verifier, scheduled job, admin verification endpoint and audit gauges.
- **Acceptance** — Check previous-hash continuity and the sealed-row guard. Run with the background sealer disabled in tests. No real key goes into Git.
- **Also review** — `backend/src/main/resources/application.yml`, `WalletMetrics.java`, `MicrometerWalletMetrics.java` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=AuditChainIntegrationTest,HmacAuditChainHasherTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C04 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/scheduling/AuditChainJob.java` | adcff643ab0e | Review |
| C04 | M | `backend/src/main/java/com/example/wallet/adapter/in/web/AdminController.java` | 982692092575 | Shared |
| C04 | ?? | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcAuditChainRepository.java` | a545427a6b33 | Review |
| C04 | ?? | `backend/src/main/java/com/example/wallet/application/port/out/AuditChainHasher.java` | 872bcd2121cf | Review |
| C04 | ?? | `backend/src/main/java/com/example/wallet/application/port/out/AuditChainRepository.java` | 1339359e6344 | Review |
| C04 | ?? | `backend/src/main/java/com/example/wallet/application/usecase/AuditChainUseCase.java` | f268249f1ff6 | Review |
| C04 | ?? | `backend/src/main/java/com/example/wallet/config/HmacAuditChainHasher.java` | 7370cce00155 | Review |
| C04 | ?? | `backend/src/main/java/com/example/wallet/domain/model/AuditChainRow.java` | 070f0b14830f | Review |
| C04 | ?? | `backend/src/main/java/com/example/wallet/domain/model/AuditChainVerification.java` | 8cdf23fe6c2b | Review |
| C04 | ?? | `backend/src/main/resources/db/migration/V16__audit_hash_chain.sql` | ccda3dcfc6a7 | Migration |
| C04 | ?? | `backend/src/test/java/com/example/wallet/AuditChainIntegrationTest.java` | 618623f25848 | Test |
| C04 | ?? | `backend/src/test/java/com/example/wallet/config/HmacAuditChainHasherTest.java` | 8b3560c6b484 | Test |
| C04 | M | `backend/src/test/resources/config/application.yml` | 77b30e5117b6 | Shared |

### C06

- [x] **Run 05 · 5ae4a24 · Section B · 15 paths** — `feat(api): standardize problem responses and database timeouts`
- **Requires** [C01](#c01), [C03](#c03), [C04](#c04)
- **Scope** — Introduce InvalidInputException, migrate callers and map framework and transient database errors. Include pool and socket timeouts and safe error handling.
- **Acceptance** — Check 400, 404, 405, 415, 500 and temporary 503 responses. Verify request IDs and no raw exception text. C05 needs this exception type.

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=GlobalExceptionHandlerTest,DatabaseResilienceIntegrationTest,ErrorHandlingIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C06 | M | `backend/src/main/java/com/example/wallet/adapter/in/web/GlobalExceptionHandler.java` | 23ea3bd910e7 | Shared |
| C06 | M | `backend/src/main/java/com/example/wallet/adapter/in/web/PaymentWebhookController.java` | 159adaac5ede | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/application/usecase/AdminQueryUseCase.java` | 06fe385179a5 | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/application/usecase/CardTopupUseCase.java` | 6522d81f53b0 | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/application/usecase/ChangeWalletStatusUseCase.java` | d1746e3a6095 | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/application/usecase/DailyLimitUseCase.java` | ad119d546cfa | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/application/usecase/ManageProfileUseCase.java` | 5c3da7d7728a | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/application/usecase/ManageScheduledTransfersUseCase.java` | ac80d54eed4b | Review |
| C06 | ?? | `backend/src/main/java/com/example/wallet/domain/exception/InvalidInputException.java` | 8e671b50754e | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/domain/model/CardValidator.java` | 6097af9e5da6 | Review |
| C06 | M | `backend/src/main/java/com/example/wallet/domain/model/RecipientRef.java` | 2a0b816decd1 | Review |
| C06 | M | `backend/src/main/resources/application.yml` | 33dab47ea04c | Shared |
| C06 | ?? | `backend/src/test/java/com/example/wallet/adapter/in/web/GlobalExceptionHandlerTest.java` | 6876a62cddde | Test |
| C06 | ?? | `backend/src/test/java/com/example/wallet/DatabaseResilienceIntegrationTest.java` | d83443f07446 | Test |
| C06 | ?? | `backend/src/test/java/com/example/wallet/ErrorHandlingIntegrationTest.java` | 5127ded691c1 | Test |

### C05

- [x] **Run 06 · bd1e247 · Section A · 8 paths** — `feat(history): add cursor pagination to the transaction feed`
- **Requires** [C06](#c06)
- **Scope** — Add the cursor, page type, port and SQL seek predicate, use case and HTTP endpoint in one change.
- **Acceptance** — Check equal timestamps, descending ID tie-breaks, final page, malformed cursor and owner isolation. Keep existing history callers working.

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=HistoryCursorTest,TransactionHistoryIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C05 | M | `backend/src/main/java/com/example/wallet/adapter/in/web/TransactionController.java` | 3caf039d0448 | Review |
| C05 | M | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcLedgerEntryRepository.java` | 4e4928ea38c3 | Review |
| C05 | M | `backend/src/main/java/com/example/wallet/application/port/out/LedgerEntryRepository.java` | a55ae3c59583 | Review |
| C05 | M | `backend/src/main/java/com/example/wallet/application/usecase/GetTransactionHistoryUseCase.java` | 0938baf2d6c3 | Review |
| C05 | ?? | `backend/src/main/java/com/example/wallet/domain/model/CursorPage.java` | 301b93303ff0 | Review |
| C05 | ?? | `backend/src/main/java/com/example/wallet/domain/model/HistoryCursor.java` | c8e7c09ff733 | Review |
| C05 | ?? | `backend/src/test/java/com/example/wallet/domain/model/HistoryCursorTest.java` | b2c44c6528f9 | Test |
| C05 | M | `backend/src/test/java/com/example/wallet/TransactionHistoryIntegrationTest.java` | 54ee4f5e2948 | Test |

### C07

- [x] **Run 07 · 342510e · Section B · 5 paths** — `feat(resilience): isolate Redis health and circuit-break the rate limiter`
- **Requires** [C06](#c06)
- **Scope** — Add Redis connection settings, failure threshold, cooldown, probes, metrics and health endpoint access.
- **Acceptance** — Check closed, open and recovery states. Database readiness must be independent of Redis health. Verify fallback still limits requests.
- **Also review** — `backend/src/main/resources/application.yml` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=RedisRateLimiterCircuitTest,RedisRateLimiterTest,HealthProbesIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C07 | M | `backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java` | 9006ec6ccd93 | Review |
| C07 | M | `backend/src/main/java/com/example/wallet/config/SecurityConfig.java` | c8114d5db4f6 | Shared |
| C07 | ?? | `backend/src/test/java/com/example/wallet/config/RedisRateLimiterCircuitTest.java` | 3c76c3aceaf2 | Test |
| C07 | M | `backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java` | eecf58b0681f | Test |
| C07 | ?? | `backend/src/test/java/com/example/wallet/HealthProbesIntegrationTest.java` | f2bf823d88aa | Test |

### C08

- [x] **Run 08 · b90d357 · Section B · 5 paths** — `feat(recipients): search the authenticated user's saved recipients`
- **Requires** [C06](#c06)
- **Scope** — Keep controller query parameters, validation, bounded owner-scoped search SQL and port together.
- **Acceptance** — Compare the original no-parameter list with filtered results. Test a second user, invalid bank code and excessive query length. This feature was missing from the first outline.

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=PaymentAliasIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C08 | M | `backend/src/main/java/com/example/wallet/adapter/in/web/RecipientController.java` | 7350f4341959 | Review |
| C08 | M | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcSavedRecipientRepository.java` | 90b3c3ff2949 | Review |
| C08 | M | `backend/src/main/java/com/example/wallet/application/port/out/SavedRecipientRepository.java` | 3231986147a5 | Review |
| C08 | M | `backend/src/main/java/com/example/wallet/application/usecase/RecipientsUseCase.java` | 1b9a11af9000 | Review |
| C08 | M | `backend/src/test/java/com/example/wallet/PaymentAliasIntegrationTest.java` | 48b9adec2fa8 | Test |

### C09

- [x] **Run 09 · 79384cc · Section B · 11 paths** — `feat(tracing): propagate HTTP and Kafka trace context through V17`
- **Requires** [C02](#c02), [C04](#c04), [C06](#c06), [C07](#c07)
- **Scope** — Include V17, the outbox model and JDBC mapping, trace codec, publisher, response filter, consumer logging and wallet observations.
- **Acceptance** — Verify propagation with tracing enabled and startup with export disabled. Old rows with null trace context must remain publishable. Do not add trace IDs as Loki labels.
- **Also review** — `backend/src/main/resources/application.yml`, `SecurityConfig.java`, `GlobalExceptionHandler.java` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=TracingPropagationIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C09 | M | `backend/pom.xml` | 1d69b63c6d94 | Shared |
| C09 | M | `backend/src/main/java/com/example/wallet/adapter/in/kafka/TransferNotificationConsumer.java` | 8eb76be44232 | Review |
| C09 | M | `backend/src/main/java/com/example/wallet/adapter/out/messaging/OutboxEventPublisher.java` | dd6a7176bec5 | Review |
| C09 | M | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcOutboxEventRepository.java` | 6bae033016dd | Review |
| C09 | M | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcWalletRepository.java` | a7da5f8aff1b | Review |
| C09 | M | `backend/src/main/java/com/example/wallet/config/RateLimitFilter.java` | 79e421ffda6e | Review |
| C09 | ?? | `backend/src/main/java/com/example/wallet/config/TraceContextCodec.java` | f103f8c87eed | Review |
| C09 | ?? | `backend/src/main/java/com/example/wallet/config/TraceIdResponseFilter.java` | 8a4c5bab1b95 | Review |
| C09 | M | `backend/src/main/java/com/example/wallet/domain/model/OutboxEvent.java` | d0ce0bd08a06 | Review |
| C09 | ?? | `backend/src/main/resources/db/migration/V17__outbox_trace_context.sql` | 184232a31515 | Migration |
| C09 | ?? | `backend/src/test/java/com/example/wallet/TracingPropagationIntegrationTest.java` | 9cee107e487d | Test |

### C10

- [x] **Run 10 · bd6906b · Section C · 9 paths** — `feat(summary): cache Bangkok monthly summaries and support eviction`
- **Requires** [C04](#c04), [C06](#c06)
- **Scope** — Add the month value object, aggregate SQL, cache interface and providers, summary endpoint and administrator eviction.
- **Acceptance** — Check month boundaries, cache hits, per-user isolation, eviction and configured TTL. Test the memory provider and check the Redis option separately.
- **Also review** — `backend/pom.xml`, `backend/src/main/resources/application.yml`, `AdminController.java` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=MonthlySummaryCacheIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C10 | M | `backend/src/main/java/com/example/wallet/adapter/in/web/SummaryController.java` | 9ef24e35af00 | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcMonthlySummaryRepository.java` | 7843cb15d547 | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/application/port/out/MonthlySummaryRepository.java` | 076293f2247d | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/application/usecase/MonthlySummaryCache.java` | 6c4d0016a870 | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/application/usecase/MonthlySummaryUseCase.java` | 85dee40c1d51 | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/config/CacheConfig.java` | e6f4e26d9036 | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/domain/model/BangkokMonth.java` | 88d433582708 | Review |
| C10 | ?? | `backend/src/main/java/com/example/wallet/domain/model/MonthlySummary.java` | 35fc6d241570 | Review |
| C10 | ?? | `backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java` | 85611cd096de | Test |

### C11

- [x] **Run 11 · da18a9a · Section C · 5 paths** — `feat(metrics): time money operations with a Spring aspect`
- **Requires** [C01](#c01), [C03](#c03), [C09](#c09)
- **Scope** — Add the annotation, aspect and AspectJ starter. Apply the annotation to top-up, transfer and reversal entry points.
- **Acceptance** — Ensure the aspect observes calls through Spring proxies and does not change transaction semantics. Check both success and exception paths.
- **Also review** — `backend/pom.xml`, `TransferUseCase.java` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=ExecutionTimingIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C11 | ?? | `backend/src/main/java/com/example/wallet/application/observability/TrackExecutionTime.java` | 351a684c5b11 | Review |
| C11 | M | `backend/src/main/java/com/example/wallet/application/usecase/ReverseTransferUseCase.java` | 05f4f3fde21e | Review |
| C11 | M | `backend/src/main/java/com/example/wallet/application/usecase/TopupUseCase.java` | abdde09d61ba | Review |
| C11 | ?? | `backend/src/main/java/com/example/wallet/config/ExecutionTimingAspect.java` | 086ee195a5dd | Review |
| C11 | ?? | `backend/src/test/java/com/example/wallet/ExecutionTimingIntegrationTest.java` | e62e66474375 | Test |

### C12

- [x] **Run 12 · 0745be7 · Section C · 12 paths** — `feat(statements): generate monthly statements with Spring Batch and V18`
- **Requires** [C05](#c05), [C09](#c09), [C10](#c10), [C11](#c11)
- **Scope** — Introduce V18, batch metadata, configuration, statement service, repository, scheduler and user/admin endpoints together.
- **Acceptance** — Check manual execution and restart for one Bangkok month. Enforce one statement per wallet/month and owner-only access. Disable automatic schema creation and job launch.
- **Also review** — `backend/pom.xml`, `backend/src/main/resources/application.yml`, `backend/src/test/resources/config/application.yml` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=MonthlyStatementJobIntegrationTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C12 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/batch/MonthlyStatementJobConfig.java` | 66027c5dbfba | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/batch/StatementJobRunner.java` | 999a2f6245ae | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/scheduling/MonthlyStatementSchedule.java` | 8cbd14a5257d | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/web/StatementController.java` | 3b7a678d2df0 | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/web/StatementJobAdminController.java` | d50e05f8d706 | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/adapter/out/persistence/JdbcMonthlyStatementRepository.java` | a78531f0e2a6 | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/application/port/out/MonthlyStatementRepository.java` | d4d9b5039a19 | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/application/usecase/MonthlyStatementService.java` | 7e6f84a902f1 | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/domain/model/MonthlyStatement.java` | c7a1503ef18e | Review |
| C12 | ?? | `backend/src/main/java/com/example/wallet/domain/model/StatementDraft.java` | 28ac989481c1 | Review |
| C12 | ?? | `backend/src/main/resources/db/migration/V18__batch_metadata_and_monthly_statements.sql` | ac8d4fd9d4fa | Migration |
| C12 | ?? | `backend/src/test/java/com/example/wallet/MonthlyStatementJobIntegrationTest.java` | 8c2789dfc10a | Test |

### C13

- [x] **Run 13 · b17bf86 · Section C · 6 paths** — `test(backend): exercise network failures and money policies`
- **Requires** [C07](#c07), [C09](#c09), [C11](#c11), [C12](#c12)
- **Scope** — Add Toxiproxy and chaos coverage plus the refreshed token, TOTP, step-up, daily limit and top-up tests.
- **Acceptance** — Run with disposable containers. Check recovery, same-key retry, no double credit and eventual outbox catch-up. Confirm tests really ran in Surefire reports.
- **Also review** — `backend/pom.xml` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=DailyTransferLimitPolicyTest,RefreshTokenUseCaseTest,StepUpPolicyTest,TopupUseCaseTest,ChaosIntegrationTest,TotpTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C13 | ?? | `backend/src/test/java/com/example/wallet/application/usecase/DailyTransferLimitPolicyTest.java` | 8dc104faad5c | Test |
| C13 | M | `backend/src/test/java/com/example/wallet/application/usecase/RefreshTokenUseCaseTest.java` | e4d2340bcbea | Test |
| C13 | ?? | `backend/src/test/java/com/example/wallet/application/usecase/StepUpPolicyTest.java` | f185dc869c8a | Test |
| C13 | ?? | `backend/src/test/java/com/example/wallet/application/usecase/TopupUseCaseTest.java` | d96c6f081ee4 | Test |
| C13 | ?? | `backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java` | be1e3f5c1d6e | Test |
| C13 | M | `backend/src/test/java/com/example/wallet/domain/model/TotpTest.java` | bc48fdcd23be | Test |

### C14

- [x] **Run 14 · fdc1310 · Section D · 15 paths** — `feat(contract): align OpenAPI, error codes and Angular DTO checks`
- **Requires** [C04](#c04), [C05](#c05), [C06](#c06), [C08](#c08), [C09](#c09), [C10](#c10), [C12](#c12)
- **Scope** — Freeze the final HTTP surface. Keep the catalog, snapshot test, reviewed JSON, generated declarations, type assertions and typed error messages in sync.
- **Acceptance** — Run the snapshot comparison without update flags. Check the compiled ProblemDetail code union, feed and statement models. Include localize types and runtime support because the message catalog uses $localize.
- **Also review** — `AdminController.java`, `frontend/angular.json` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=ApiErrorCodeCatalogTest,OpenApiContractSnapshotTest" test } finally { Pop-Location }
npm.cmd --prefix frontend run api:check
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C14 | ?? | `backend/src/main/java/com/example/wallet/adapter/in/web/ApiErrorCode.java` | be6577f6f08d | Review |
| C14 | M | `backend/src/main/java/com/example/wallet/config/OpenApiConfig.java` | fb956ef56c2d | Review |
| C14 | ?? | `backend/src/test/java/com/example/wallet/adapter/in/web/ApiErrorCodeCatalogTest.java` | 99a3fe990c09 | Test |
| C14 | ?? | `backend/src/test/java/com/example/wallet/OpenApiContractSnapshotTest.java` | 7c0fc749225a | Test |
| C14 | ?? | `docs/openapi.json` | 538011697de9 | Generated |
| C14 | ?? | `frontend/.prettierignore` | 5e434b2cd82b | Review |
| C14 | M | `frontend/package-lock.json` | bde81e3975b5 | Shared |
| C14 | M | `frontend/package.json` | b234b69cc754 | Shared |
| C14 | ?? | `frontend/src/app/core/errors/error-messages.ts` | 6341a16acff5 | Review |
| C14 | ?? | `frontend/src/app/core/models/api-contract.ts` | 1a8679950137 | Review |
| C14 | ?? | `frontend/src/app/core/models/api-schema.d.ts` | 254c3e91e663 | Generated |
| C14 | M | `frontend/src/app/core/models/wallet.models.ts` | 689058362afa | Review |
| C14 | M | `frontend/tsconfig.app.json` | 4462994131d1 | Review |
| C14 | ?? | `frontend/tsconfig.contract.json` | e7cd4dbb2c86 | Review |
| C14 | M | `frontend/tsconfig.spec.json` | fb715ed1b99d | Review |

### C15

- [x] **Run 15 · e2f97c3 · Section D · 5 paths** — `test(events): validate completed and reversed transfer payloads`
- **Requires** [C03](#c03), [C09](#c09), [C11](#c11)
- **Scope** — Include both versioned schemas and fixtures, the validator dependency and producer/consumer contract test.
- **Acceptance** — Both example payloads must validate. Check the event ID header independently of the JSON body and review schema compatibility.
- **Also review** — `backend/pom.xml` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=KafkaEventContractTest" test } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C15 | ?? | `backend/src/test/java/com/example/wallet/KafkaEventContractTest.java` | b5bb4467bba4 | Test |
| C15 | ?? | `docs/events/examples/wallet.transfer.completed.v1.json` | 187290ef5cc1 | Review |
| C15 | ?? | `docs/events/examples/wallet.transfer.reversed.v1.json` | 22e4fe04e456 | Review |
| C15 | ?? | `docs/events/wallet.transfer.completed.v1.schema.json` | d8512ba8e86c | Review |
| C15 | ?? | `docs/events/wallet.transfer.reversed.v1.schema.json` | e8f82b465764 | Review |

### C16

- [x] **Run 16 · 5373f2a · Section E · 81 paths** — `refactor(domain): introduce framework-independent Angular wallet contracts`
- **Requires** [C14](#c14)
- **Scope** — Add pure entities, repository abstractions, Either, failure types and use cases. Leave active screens intact.
- **Acceptance** — Check relative imports stay inside domain and no Angular imports appear. A production build alone can miss unreferenced files. Repeat after C17 and C18.

```powershell
npm.cmd --prefix frontend test -- --watch=false --include="src/app/domain/**/*.spec.ts"
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C16 | ?? | `frontend/src/app/domain/entities/account/account.entity.ts` | ad5edffba0c7 | Review |
| C16 | ?? | `frontend/src/app/domain/entities/admin/admin.entity.ts` | 412f0b01a7ee | Review |
| C16 | ?? | `frontend/src/app/domain/entities/card/card-topup.entity.ts` | ffbcd3d80837 | Review |
| C16 | ?? | `frontend/src/app/domain/entities/mailbox/mock-email.entity.ts` | 65a6c9e08016 | Review |
| C16 | ?? | `frontend/src/app/domain/entities/notification/notification.entity.ts` | 00153649374f | Review |
| C16 | ?? | `frontend/src/app/domain/entities/recipient/recipient.entity.ts` | 3c3e852be3d3 | Review |
| C16 | ?? | `frontend/src/app/domain/entities/scheduled/scheduled-transfer.entity.ts` | 4fc81284b4c2 | Review |
| C16 | ?? | `frontend/src/app/domain/entities/transfer/transfer.entity.ts` | 7d5974f86ea8 | Review |
| C16 | ?? | `frontend/src/app/domain/entities/wallet/transaction.entity.ts` | 595089dd800f | Review |
| C16 | ?? | `frontend/src/app/domain/entities/wallet/wallet.entity.ts` | bf6bb919da5b | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/account.repository.ts` | cad4c50f02d8 | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/admin.repository.ts` | 09ec7c55bf33 | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/card-topup.repository.ts` | b28e3082e2ff | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/mailbox.repository.ts` | 04a88da09515 | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/notification.repository.ts` | be9e3bd0c65d | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/recipient.repository.ts` | 740cf1155422 | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/scheduled-transfer.repository.ts` | 0ac9a3e011b5 | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/transfer.repository.ts` | e3181672cf31 | Review |
| C16 | ?? | `frontend/src/app/domain/repositories/wallet.repository.ts` | 36db9aac6821 | Review |
| C16 | ?? | `frontend/src/app/domain/shared/either.spec.ts` | bb6a892c9bde | Test |
| C16 | ?? | `frontend/src/app/domain/shared/either.ts` | c2b8787fb25f | Review |
| C16 | ?? | `frontend/src/app/domain/shared/failure.entity.ts` | 523a5de631b0 | Review |
| C16 | ?? | `frontend/src/app/domain/shared/idempotency-key.provider.ts` | 37f2c6e11ec9 | Review |
| C16 | ?? | `frontend/src/app/domain/shared/page.entity.ts` | cbd414217729 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/change-password.use-case.ts` | bf1b15587180 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/disable-mfa.use-case.ts` | 12bea81b651e | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/enable-mfa.use-case.ts` | 136e05e1c10a | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/start-mfa-setup.use-case.ts` | 435b34bdb1c8 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/update-profile.use-case.ts` | 2eff22f8c4ad | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/view-mfa-status.use-case.ts` | 273100a3d077 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/account/view-profile.use-case.ts` | 6a718637d71d | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/change-daily-limit.use-case.ts` | f9c12247abd7 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/change-wallet-status.use-case.ts` | 250477ace4d4 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/dismiss-risk-alert.use-case.ts` | 65e08262efcb | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/freeze-from-risk-alert.use-case.ts` | 4c68b5c80cd4 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/list-admin-transactions.use-case.ts` | 76fcb35f1878 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/list-admin-wallets.use-case.ts` | a920403c2094 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/list-audit-logs.use-case.ts` | ee41a877a37f | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/list-risk-alerts.use-case.ts` | c396e5cc1929 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/list-statement-jobs.use-case.ts` | 3a8219d5ef87 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/list-webhook-deliveries.use-case.ts` | 70c54ce0dff0 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/retry-webhook-delivery.use-case.ts` | 0ffc4adfca2d | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/reverse-transfer.use-case.ts` | c57d4ae73087 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/run-reconciliation.use-case.ts` | 7e115ee01257 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/admin/run-statement-job.use-case.ts` | cb4a0af2f8b9 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/card-topup/delete-saved-card.use-case.ts` | af2ba162df08 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/card-topup/list-saved-cards.use-case.ts` | 4a1fb2055a7c | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/card-topup/start-card-topup.use-case.ts` | c10d45eaa9b7 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/card-topup/verify-card-topup3ds.use-case.ts` | a98fccabcdae | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/history/download-monthly-statement.use-case.ts` | 7474e1e0d52c | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/history/export-transactions-csv.use-case.ts` | 3be25173f7c6 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/history/view-transaction-feed.use-case.ts` | 3dad980ba4e4 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/mailbox/list-mock-emails.use-case.ts` | 360210fcf292 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/notification/count-unread-notifications.use-case.ts` | 0c2778f3f583 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/notification/list-notifications.use-case.ts` | 62c1d02dad12 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/notification/mark-all-notifications-read.use-case.ts` | cc93a06a0683 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/notification/mark-notification-read.use-case.ts` | 8f1daa78147e | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/link-payment-alias.use-case.ts` | 5f46a3adb151 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/list-banks.use-case.ts` | 7d9bdc660f59 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/list-payment-aliases.use-case.ts` | d4fa937884d1 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/list-saved-recipients.use-case.ts` | 3e20f76a51af | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/look-up-recipient.use-case.ts` | 4bcc475e8da4 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/save-recipient.use-case.ts` | f186339df32f | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/search-saved-recipients.use-case.ts` | 942ad45ed982 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/recipient/unlink-payment-alias.use-case.ts` | c1d7c1746f07 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/scheduled-transfer/cancel-scheduled-transfer.use-case.ts` | ee84d2a88c46 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/scheduled-transfer/create-scheduled-transfer.use-case.ts` | f49af5774df3 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/scheduled-transfer/list-scheduled-transfers.use-case.ts` | e7541f9258b3 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/scheduled-transfer/pause-scheduled-transfer.use-case.ts` | 90975668df04 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/scheduled-transfer/resume-scheduled-transfer.use-case.ts` | 0c02bc71aa1f | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/transfer/add-favorite-transfer.use-case.ts` | 5a5cbe5b5d4b | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/transfer/delete-favorite-transfer.use-case.ts` | dfd8628fc482 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/transfer/list-favorite-transfers.use-case.ts` | c737c8f94ceb | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/transfer/request-transfer-otp.use-case.ts` | 9eb049891830 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts` | b0f1bbbda991 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/transfer/view-transfer-receipt.use-case.ts` | 50f60c38d98d | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/wallet/top-up-wallet.use-case.ts` | fcec1ccd7a3c | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/wallet/view-daily-limit.use-case.ts` | d6455f354d61 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/wallet/view-daily-summary.use-case.ts` | a92124a7089c | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/wallet/view-recent-transactions.use-case.ts` | eff30925cf97 | Review |
| C16 | ?? | `frontend/src/app/domain/usecases/wallet/view-wallet.use-case.ts` | b4e1d9ff03d8 | Review |

### C20

- [x] **Run 17 · d746dd0 · Section E · 13 paths** — `feat(errors): add Angular problem handling and safe retry policies`
- **Requires** [C14](#c14), [C16](#c16)
- **Scope** — Add the parser, toast host, global handler, connectivity service, interceptors and unit tests before data adapters. Defer interception of real requests to C18.
- **Acceptance** — Test 429 retry hints, offline errors, timeouts and uncertain money outcomes. Do not automatically retry a money POST. C23 owns the browser scenario because it imports axe.
- **Also review** — `frontend/src/app/app.config.ts` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend test -- --watch=false --include="src/app/core/errors/**/*.spec.ts"
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C20 | ?? | `frontend/src/app/core/errors/connectivity.service.ts` | b86ea08218f3 | Review |
| C20 | ?? | `frontend/src/app/core/errors/error-messages.spec.ts` | a3eaf3fb6275 | Test |
| C20 | ?? | `frontend/src/app/core/errors/error.interceptor.spec.ts` | 3bd9700406c4 | Test |
| C20 | ?? | `frontend/src/app/core/errors/error.interceptor.ts` | 176a25cdb87b | Review |
| C20 | ?? | `frontend/src/app/core/errors/global-error-handler.spec.ts` | 03c302a68750 | Test |
| C20 | ?? | `frontend/src/app/core/errors/global-error-handler.ts` | 0e7f1a34b3dd | Review |
| C20 | ?? | `frontend/src/app/core/errors/http-error.spec.ts` | 9aaec30d3e61 | Test |
| C20 | ?? | `frontend/src/app/core/errors/http-error.ts` | 61202cfba075 | Review |
| C20 | ?? | `frontend/src/app/core/errors/resilience.interceptor.spec.ts` | 00d0be7b8b31 | Test |
| C20 | ?? | `frontend/src/app/core/errors/resilience.interceptor.ts` | 08e5f96071b1 | Review |
| C20 | ?? | `frontend/src/app/core/errors/toast-host.component.ts` | f6882af74469 | Review |
| C20 | ?? | `frontend/src/app/core/errors/toast.service.spec.ts` | 4bf7bf9dd5ad | Test |
| C20 | ?? | `frontend/src/app/core/errors/toast.service.ts` | db3c5e2a1ed1 | Review |

### C17

- [x] **Run 18 · 35062b8 · Section E · 35 paths** — `refactor(data): bind repository adapters and Angular domain providers`
- **Requires** [C14](#c14), [C16](#c16), [C20](#c20)
- **Scope** — Add core/api clients, repository implementations, DTO mappers, provider factories, admin and saved-recipient facades and test providers.
- **Acceptance** — Check wallet API specs, mapper output and provider resolution. Keep old core/services paths until C18. The admin provider imports its facade directly.
- **Also review** — `frontend/angular.json`, `frontend/src/app/app.config.ts` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend test -- --watch=false --include="src/app/core/api/**/*.spec.ts"
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C17 | ?? | `frontend/src/app/core/api/account-api.service.ts` | c7a4c791c24a | Review |
| C17 | ?? | `frontend/src/app/core/api/admin-api.service.ts` | b72f1c778a95 | Review |
| C17 | ?? | `frontend/src/app/core/api/notification-api.service.ts` | eda81dc9a45d | Review |
| C17 | ?? | `frontend/src/app/core/api/recipient-api.service.ts` | 8104168a15b6 | Review |
| C17 | ?? | `frontend/src/app/core/api/scheduled-transfer-api.service.ts` | 3a5005adac0b | Review |
| C17 | ?? | `frontend/src/app/core/api/wallet-api.service.spec.ts` | a877777ef7d0 | Test |
| C17 | ?? | `frontend/src/app/core/api/wallet-api.service.ts` | 18ca2a1b4667 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/account.repository.impl.ts` | a1fc1c5cab20 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/account.repository.mapper.ts` | d5204f521bee | Review |
| C17 | ?? | `frontend/src/app/data/repositories/admin.repository.impl.ts` | 3fb17061de3e | Review |
| C17 | ?? | `frontend/src/app/data/repositories/admin.repository.mapper.ts` | 0fb2e0aed6c5 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/card-topup.repository.impl.ts` | fc909da27a32 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/card-topup.repository.mapper.ts` | 13ef6c16af14 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/idempotency-key.provider.impl.ts` | d230f9804a6b | Review |
| C17 | ?? | `frontend/src/app/data/repositories/mailbox.repository.impl.ts` | 8adc290edde4 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/mailbox.repository.mapper.ts` | fbb030b40a18 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/notification.repository.impl.ts` | d3611e152317 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/notification.repository.mapper.ts` | 3d9dae3d1d92 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/page.mapper.ts` | 56981c4d402c | Review |
| C17 | ?? | `frontend/src/app/data/repositories/recipient.repository.impl.ts` | 13c9c517de5a | Review |
| C17 | ?? | `frontend/src/app/data/repositories/recipient.repository.mapper.ts` | 5ded25d7a270 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/scheduled-transfer.repository.impl.ts` | dca4d6caa53d | Review |
| C17 | ?? | `frontend/src/app/data/repositories/scheduled-transfer.repository.mapper.ts` | df5878f2c8ec | Review |
| C17 | ?? | `frontend/src/app/data/repositories/to-either.spec.ts` | e85b7dfc5948 | Test |
| C17 | ?? | `frontend/src/app/data/repositories/to-either.ts` | 1fb550672b02 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/transfer.repository.impl.ts` | 5e191f9a617b | Review |
| C17 | ?? | `frontend/src/app/data/repositories/transfer.repository.mapper.ts` | 1d0d93f97b94 | Review |
| C17 | ?? | `frontend/src/app/data/repositories/wallet.repository.impl.spec.ts` | f1448f738e42 | Test |
| C17 | ?? | `frontend/src/app/data/repositories/wallet.repository.impl.ts` | d6492570739d | Review |
| C17 | ?? | `frontend/src/app/data/repositories/wallet.repository.mapper.ts` | 2e8d3f1d5421 | Review |
| C17 | ?? | `frontend/src/app/features/admin/data-access/admin.facade.ts` | 679cde3d6573 | Review |
| C17 | ?? | `frontend/src/app/injection.admin.ts` | 6dcfa4307a06 | Review |
| C17 | ?? | `frontend/src/app/injection.ts` | 346958a717f7 | Review |
| C17 | ?? | `frontend/src/app/shared/recipient/data-access/saved-recipients.facade.ts` | fd987feb1a1b | Review |
| C17 | ?? | `frontend/src/test-providers.ts` | 947000082192 | Review |

### C19

- [x] **Run 19 · 596f59a · Section E · 21 paths** — `feat(state): add session cleanup and NgRx wallet and history stores`
- **Requires** [C14](#c14), [C16](#c16), [C17](#c17), [C20](#c20)
- **Scope** — Add actions, reducers, effects, selectors, facades and store tests. Keep the history file facade with its barrel export. Introduce role and session APIs.
- **Acceptance** — Verify sign-out resets state and history filters cannot mix results. Retain existing cleanup until moved draft services register in C18. If that cannot be isolated, combine C19, C21 and C18.
- **Also review** — `frontend/package.json`, `frontend/package-lock.json`, `frontend/src/app/app.config.ts` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend test -- --watch=false --include="src/app/**/*.store.spec.ts" --include="src/app/core/auth/*.spec.ts" --include="src/app/core/session/*.spec.ts"
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C19 | M | `frontend/src/app/core/auth/auth.service.spec.ts` | 12f197cfe90d | Shared |
| C19 | M | `frontend/src/app/core/auth/auth.service.ts` | 13025d95fc0d | Shared |
| C19 | ?? | `frontend/src/app/core/session/index.ts` | 8a88cdf4cdab | Review |
| C19 | ?? | `frontend/src/app/core/session/session-cleanup.service.spec.ts` | 5d92217acae3 | Test |
| C19 | ?? | `frontend/src/app/core/session/session-cleanup.service.ts` | 6a984ab80f2d | Review |
| C19 | ?? | `frontend/src/app/core/session/session.actions.ts` | e1d662ffe3af | Review |
| C19 | ?? | `frontend/src/app/core/session/session.effects.ts` | 171661f68d3f | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/devtools-sanitizers.ts` | 3b6010d03a79 | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/index.ts` | cb03cf04b151 | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/wallet.actions.ts` | 50758055b4c6 | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/wallet.effects.ts` | 0635d100091b | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/wallet.facade.ts` | 622b6abb278e | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/wallet.reducer.ts` | dbd553eaab07 | Review |
| C19 | ?? | `frontend/src/app/core/state/wallet/wallet.store.spec.ts` | 6c37e4cf2da9 | Test |
| C19 | ?? | `frontend/src/app/features/history/data-access/history-files.facade.ts` | 517adbe05a20 | Review |
| C19 | ?? | `frontend/src/app/features/history/data-access/history.actions.ts` | a0dcd2bf9256 | Review |
| C19 | ?? | `frontend/src/app/features/history/data-access/history.effects.ts` | 91cdcac2898b | Review |
| C19 | ?? | `frontend/src/app/features/history/data-access/history.facade.ts` | eb784efd60b7 | Review |
| C19 | ?? | `frontend/src/app/features/history/data-access/history.reducer.ts` | 3b1a90763dc8 | Review |
| C19 | ?? | `frontend/src/app/features/history/data-access/history.store.spec.ts` | 4043e58dd229 | Test |
| C19 | ?? | `frontend/src/app/features/history/data-access/index.ts` | 80273ab5eb42 | Review |

### C21

- [x] **Run 20 · 4d466da · Section E · 31 paths** — `feat(ui): prepare permissions, notifications and recipient controls`
- **Requires** [C17](#c17), [C19](#c19), [C20](#c20)
- **Scope** — Add browser APIs, role and permission directives, the new stream client, receipt export, recipient helpers, admin job view and locale controls.
- **Acceptance** — Check permission denial, unsupported browser APIs, autocomplete, THB display and receipt export. Keep the existing notification service path until the shell switches in C18.
- **Also review** — `frontend/src/app/app.config.ts` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend test -- --watch=false --include="src/app/core/permissions/*.spec.ts" --include="src/app/shared/**/*.spec.ts" --include="src/app/core/notifications/*.spec.ts"
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C21 | ?? | `frontend/src/app/core/i18n/language-switcher.component.ts` | 925b0fe58b25 | Review |
| C21 | ?? | `frontend/src/app/core/i18n/locale.service.spec.ts` | 20fd26dc2e10 | Test |
| C21 | ?? | `frontend/src/app/core/i18n/locale.service.ts` | 2af240108444 | Review |
| C21 | ?? | `frontend/src/app/core/notifications/desktop-notification.service.spec.ts` | de1e10e4b725 | Test |
| C21 | ?? | `frontend/src/app/core/notifications/desktop-notification.service.ts` | c75b62bdbe61 | Review |
| C21 | ?? | `frontend/src/app/core/notifications/notification-stream.service.ts` | d5c4d2b1b3fb | Review |
| C21 | ?? | `frontend/src/app/core/permissions/browser-capability.service.ts` | b50f99b905b3 | Review |
| C21 | ?? | `frontend/src/app/core/permissions/browser-permission.service.spec.ts` | 836293e2e04f | Test |
| C21 | ?? | `frontend/src/app/core/permissions/browser-permission.service.ts` | faa7403b4bfd | Review |
| C21 | ?? | `frontend/src/app/core/permissions/browser-window.ts` | 34bb277a9152 | Review |
| C21 | ?? | `frontend/src/app/features/account/desktop-notifications.component.ts` | bae848300ae6 | Review |
| C21 | ?? | `frontend/src/app/features/admin/domain/admin-rules.spec.ts` | 24811a38d38a | Test |
| C21 | ?? | `frontend/src/app/features/admin/domain/admin-rules.ts` | 5acf789dcd10 | Review |
| C21 | ?? | `frontend/src/app/features/admin/statement-jobs.component.ts` | e961f2b095e9 | Review |
| C21 | ?? | `frontend/src/app/features/receipt/receipt-export.service.spec.ts` | 2113888622a4 | Test |
| C21 | ?? | `frontend/src/app/features/receipt/receipt-export.service.ts` | 66b6df8c2828 | Review |
| C21 | ?? | `frontend/src/app/shared/directives/browser-capability.directive.ts` | dbd0a8e3cd75 | Review |
| C21 | ?? | `frontend/src/app/shared/directives/has-role.directive.spec.ts` | da697a897c90 | Test |
| C21 | ?? | `frontend/src/app/shared/directives/has-role.directive.ts` | 3f02712e9d69 | Review |
| C21 | ?? | `frontend/src/app/shared/directives/permission-directives.spec.ts` | 0b8015052463 | Test |
| C21 | ?? | `frontend/src/app/shared/directives/permission-state.directive.ts` | 4e804341dacf | Review |
| C21 | ?? | `frontend/src/app/shared/mock-email/otp-code.spec.ts` | 72e6a33c6540 | Test |
| C21 | ?? | `frontend/src/app/shared/mock-email/otp-code.ts` | ee8142278bcc | Review |
| C21 | ?? | `frontend/src/app/shared/money/thb-currency.pipe.spec.ts` | 25cd0bdf8ad1 | Test |
| C21 | ?? | `frontend/src/app/shared/money/thb-currency.pipe.ts` | 4594ea66bfa5 | Review |
| C21 | ?? | `frontend/src/app/shared/money/thb-format.ts` | f6b68334e7fd | Review |
| C21 | ?? | `frontend/src/app/shared/recipient/recipient-autocomplete.component.spec.ts` | a5242e4079a0 | Test |
| C21 | ?? | `frontend/src/app/shared/recipient/recipient-autocomplete.component.ts` | 8acbd27b9cb0 | Review |
| C21 | ?? | `frontend/src/app/shared/recipient/recipient-icon.ts` | 546c8a223c36 | Review |
| C21 | ?? | `frontend/src/app/shared/recipient/recipient-search.spec.ts` | 3e14ea29a5b1 | Test |
| C21 | ?? | `frontend/src/app/shared/recipient/recipient-search.ts` | 91054febd3a1 | Review |

### C18

- [x] **Run 21 · 61147e7 · Section E · 88 paths** — `refactor(ui): switch routes and screens to facades and feature components`
- **Requires** [C16](#c16), [C17](#c17), [C19](#c19), [C20](#c20), [C21](#c21)
- **Scope** — Switch the composition root, shell, routes, feature screens and shared controls in one coordinated cutover. Retire the 14 old paths only with their callers.
- **Acceptance** — Check login, transfer retry, receipt, history, favorites, 3DS, mailbox, profile and admin routes. Verify a logout clears draft state. Search for stale imports. Include live interceptor, store and locale registration here.
- **Also review** — `frontend/src/app/core/auth/auth.service.ts`, `frontend/src/app/core/auth/auth.service.spec.ts` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend test -- --watch=false
npm.cmd --prefix frontend run build
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C18 | ?? | `frontend/src/app/admin.routes.ts` | ecbf97c767f6 | Review |
| C18 | M | `frontend/src/app/app.config.ts` | d5084caf3036 | Shared |
| C18 | M | `frontend/src/app/app.html` | 60ad494f7223 | Review |
| C18 | M | `frontend/src/app/app.routes.ts` | 33888d2b12d1 | Review |
| C18 | M | `frontend/src/app/app.ts` | c524b0d047af | Review |
| C18 | D | `frontend/src/app/core/layout/app-shell.component.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/account-api.service.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/admin-api.service.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/notification-api.service.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/notification-stream.service.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/recipient-api.service.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/scheduled-transfer-api.service.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/wallet-api.service.spec.ts` | - | Move check |
| C18 | D | `frontend/src/app/core/services/wallet-api.service.ts` | - | Move check |
| C18 | M | `frontend/src/app/features/account/account.component.ts` | 315e7c29fedf | Review |
| C18 | M | `frontend/src/app/features/account/change-password.component.spec.ts` | 55374dc9c783 | Test |
| C18 | M | `frontend/src/app/features/account/change-password.component.ts` | 16f03ea12b49 | Review |
| C18 | ?? | `frontend/src/app/features/account/data-access/account.facade.ts` | e54e6acdb05e | Review |
| C18 | ?? | `frontend/src/app/features/account/data-access/linked-accounts.facade.ts` | b22f5e5a6b90 | Review |
| C18 | M | `frontend/src/app/features/account/linked-accounts.component.spec.ts` | 66be882cb812 | Test |
| C18 | M | `frontend/src/app/features/account/linked-accounts.component.ts` | 02b12ce759de | Review |
| C18 | M | `frontend/src/app/features/account/profile.component.ts` | 88c2fb843c77 | Review |
| C18 | M | `frontend/src/app/features/account/two-factor.component.spec.ts` | 6dd34be6d585 | Test |
| C18 | M | `frontend/src/app/features/account/two-factor.component.ts` | e064707207bf | Review |
| C18 | M | `frontend/src/app/features/admin/admin.component.spec.ts` | 70490d426c88 | Test |
| C18 | M | `frontend/src/app/features/admin/admin.component.ts` | 8259a3ddabbe | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-audit-log.component.ts` | f98d7ad672c0 | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-pager.component.ts` | 6d23c6fb7ba8 | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-reconciliation.component.ts` | 0487d28b5141 | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-risk-alerts.component.ts` | ece239ed5c87 | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-transactions.component.ts` | f9cc56549732 | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-wallets.component.ts` | 12657af1788c | Review |
| C18 | ?? | `frontend/src/app/features/admin/ui/admin-webhooks.component.ts` | 6c48b26de1b6 | Review |
| C18 | M | `frontend/src/app/features/auth/login.component.ts` | 920a45988869 | Review |
| C18 | M | `frontend/src/app/features/auth/register.component.ts` | 9da9bef67947 | Review |
| C18 | D | `frontend/src/app/features/dashboard/card-topup-session.service.ts` | - | Move check |
| C18 | M | `frontend/src/app/features/dashboard/card-topup.component.ts` | 9b914e63026a | Review |
| C18 | M | `frontend/src/app/features/dashboard/dashboard.component.ts` | 0f94492ce3eb | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/data-access/card-topup-session.service.spec.ts` | c5d4ba132d60 | Test |
| C18 | ?? | `frontend/src/app/features/dashboard/data-access/card-topup-session.service.ts` | 9b00b064c56d | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/data-access/card-topup.facade.ts` | 3df810b79f8d | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/data-access/dashboard.facade.ts` | c9b20a686ff8 | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/data-access/favorites.facade.ts` | 2a8d9d4a7959 | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/domain/card-brand.spec.ts` | a40df5b57f62 | Test |
| C18 | ?? | `frontend/src/app/features/dashboard/domain/card-brand.ts` | 1ef22bff0707 | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/favorites/favorites.component.spec.ts` | 104333fd449b | Test |
| C18 | ?? | `frontend/src/app/features/dashboard/favorites/favorites.component.ts` | c808bdef98bf | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/ui/card-3ds-email-banner.component.ts` | 6d271458b61b | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/ui/card-3ds-step.component.ts` | 0c7be3dfba5b | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/ui/card-topup-result.component.ts` | 8bf5daeb3393 | Review |
| C18 | ?? | `frontend/src/app/features/dashboard/ui/saved-cards.component.ts` | 4a31f7672ebf | Review |
| C18 | D | `frontend/src/app/features/favorites/favorites.component.spec.ts` | - | Move check |
| C18 | D | `frontend/src/app/features/favorites/favorites.component.ts` | - | Move check |
| C18 | ?? | `frontend/src/app/features/history/domain/period.spec.ts` | 1ed83e67bbcc | Test |
| C18 | ?? | `frontend/src/app/features/history/domain/period.ts` | ebc31a06b0f3 | Review |
| C18 | M | `frontend/src/app/features/history/history.component.spec.ts` | 08b5e8315604 | Test |
| C18 | M | `frontend/src/app/features/history/history.component.ts` | b5c8d37c99ee | Review |
| C18 | ?? | `frontend/src/app/features/mailbox/data-access/mailbox.facade.ts` | 915b48ba2aa4 | Review |
| C18 | M | `frontend/src/app/features/mailbox/mailbox.component.ts` | e3bdae98107c | Review |
| C18 | ?? | `frontend/src/app/features/receipt/data-access/receipt.facade.ts` | f6a7802fcc06 | Review |
| C18 | M | `frontend/src/app/features/receipt/receipt-image.ts` | 07775bab79bc | Review |
| C18 | M | `frontend/src/app/features/receipt/receipt.component.spec.ts` | 7977b977b642 | Test |
| C18 | M | `frontend/src/app/features/receipt/receipt.component.ts` | 5b51f882ff80 | Review |
| C18 | ?? | `frontend/src/app/features/transfer/data-access/scheduled-transfers.facade.ts` | ae1452556630 | Review |
| C18 | ?? | `frontend/src/app/features/transfer/data-access/transfer-session.service.spec.ts` | 5bb8b4d5ff92 | Test |
| C18 | ?? | `frontend/src/app/features/transfer/data-access/transfer-session.service.ts` | 3528f9c014ee | Review |
| C18 | ?? | `frontend/src/app/features/transfer/data-access/transfer.facade.ts` | 89825f7858bb | Review |
| C18 | ?? | `frontend/src/app/features/transfer/domain/initials.spec.ts` | 69791e4dd554 | Test |
| C18 | ?? | `frontend/src/app/features/transfer/domain/initials.ts` | e9742a88ae2b | Review |
| C18 | ?? | `frontend/src/app/features/transfer/domain/schedule-time.spec.ts` | 2215f6607444 | Test |
| C18 | ?? | `frontend/src/app/features/transfer/domain/schedule-time.ts` | d5631a04f216 | Review |
| C18 | ?? | `frontend/src/app/features/transfer/domain/transfer-rules.spec.ts` | 66d805f646da | Test |
| C18 | ?? | `frontend/src/app/features/transfer/domain/transfer-rules.ts` | bb8c50da276e | Review |
| C18 | M | `frontend/src/app/features/transfer/scheduled-transfers.component.spec.ts` | f7a9bb424586 | Test |
| C18 | M | `frontend/src/app/features/transfer/scheduled-transfers.component.ts` | 7427f8abbcce | Review |
| C18 | D | `frontend/src/app/features/transfer/transfer-session.service.spec.ts` | - | Move check |
| C18 | D | `frontend/src/app/features/transfer/transfer-session.service.ts` | - | Move check |
| C18 | M | `frontend/src/app/features/transfer/transfer.component.spec.ts` | e9eb5ceacfbb | Test |
| C18 | M | `frontend/src/app/features/transfer/transfer.component.ts` | d5666158a46d | Review |
| C18 | ?? | `frontend/src/app/features/transfer/ui/otp-email-banner.component.ts` | e6d68c09d0af | Review |
| C18 | ?? | `frontend/src/app/features/transfer/ui/transfer-confirm.component.ts` | 86aff0d2d655 | Review |
| C18 | ?? | `frontend/src/app/features/transfer/ui/transfer-otp-modal.component.ts` | 2457167f592b | Review |
| C18 | ?? | `frontend/src/app/layout/app-shell.component.ts` | 48f376cd47e1 | Review |
| C18 | ?? | `frontend/src/app/shared/notifications/data-access/notifications.facade.ts` | 4010b463ebd7 | Review |
| C18 | M | `frontend/src/app/shared/notifications/notification-bell.component.spec.ts` | 2df2576156cf | Test |
| C18 | M | `frontend/src/app/shared/notifications/notification-bell.component.ts` | 0eb25da2578e | Review |
| C18 | M | `frontend/src/app/shared/recipient/recipient-draft.ts` | a7d9adca470b | Review |
| C18 | M | `frontend/src/app/shared/recipient/recipient-fields.component.ts` | 5fe86f7fa0c5 | Review |

### C22

- [x] **Run 22 · 6d43168 · Section E · 10 paths** — `feat(i18n): build English and Thai bundles and route localized pages`
- **Requires** [C14](#c14), [C18](#c18), [C21](#c21)
- **Scope** — Finish extraction, Thai translation resources, locale build configurations, styles, nginx fallback and localized E2E tests. Markers travel with their owning components.
- **Acceptance** — Compare regenerated catalogs in a disposable copy. Build both locales, deep-link to /th/, switch languages on the same receipt and test narrow screens.
- **Also review** — `frontend/package.json` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend run i18n:th
npm.cmd --prefix frontend run build
npm.cmd --prefix frontend run e2e -- i18n.spec.ts
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C22 | M | `frontend/angular.json` | 099243161657 | Shared |
| C22 | ?? | `frontend/e2e/i18n.spec.ts` | 510991bf2013 | Test |
| C22 | M | `frontend/nginx.conf` | a6c223219371 | Shared |
| C22 | ?? | `frontend/scripts/build-th-xlf.mjs` | 180cb6f37cc3 | Review |
| C22 | ?? | `frontend/scripts/mark-i18n.mjs` | 2a33dac87b62 | Review |
| C22 | ?? | `frontend/scripts/ternary-i18n.mjs` | 24f7818efaca | Review |
| C22 | ?? | `frontend/src/locale/messages.th.xlf` | cfdbb592a081 | Generated |
| C22 | ?? | `frontend/src/locale/messages.xlf` | 977ec5df6946 | Generated |
| C22 | ?? | `frontend/src/locale/th.json` | ad48a939c3dd | Review |
| C22 | M | `frontend/src/styles.scss` | 488077c7164e | Shared |

### C23

- [x] **Run 23 · 8411733 · Section E · 7 paths** — `test(frontend): enforce layer boundaries and accessible user flows`
- **Requires** [C18](#c18), [C22](#c22)
- **Scope** — Add the ESLint rule, architecture guide, agent instructions, accessibility and error-path suites and updated wallet browser scenario.
- **Acceptance** — Require zero layering violations, no serious or critical axe failures and green wallet scenarios. Check the admin path with disposable admin fixtures where available.
- **Also review** — `frontend/package.json`, `frontend/package-lock.json`, `frontend/angular.json`, `frontend/src/styles.scss` in the [split guide](#split-guide-for-shared-paths).

```powershell
npm.cmd --prefix frontend run lint
npm.cmd --prefix frontend run e2e
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C23 | M | `AGENTS.md` | d979362dceb9 | Review |
| C23 | ?? | `docs/frontend-architecture.md` | 0ef8568aa878 | Review |
| C23 | ?? | `frontend/e2e/accessibility.spec.ts` | 648e3f9ee9d7 | Test |
| C23 | ?? | `frontend/e2e/error-paths.spec.ts` | e9f7c4b573d4 | Test |
| C23 | M | `frontend/e2e/wallet-phase1.spec.ts` | 4b0edc3c886a | Test |
| C23 | M | `frontend/eslint.config.js` | c68fdf717d07 | Review |
| C23 | ?? | `frontend/eslint/architecture-boundaries.js` | 674cf4ba759c | Review |

### C24

- [x] **Run 24 · dcd8004 · Section F · 8 paths** — `feat(logging): collect container logs in Loki with Alloy`
- **Requires** [C09](#c09), [C22](#c22)
- **Scope** — Add access logging, log collection, retention configuration, Loki provisioning, logs dashboard and scrape target.
- **Acceptance** — Check ingestion for API and frontend. Verify no raw tokens, passwords or sensitive payloads appear in labels or logs. Keep the base stack usable without exporters.
- **Also review** — `frontend/nginx.conf` in the [split guide](#split-guide-for-shared-paths).

```powershell
docker compose --profile app --profile observability config --quiet
docker compose --profile observability logs --tail 30 alloy loki
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C24 | ?? | `backend/src/main/java/com/example/wallet/config/ApiAccessLogFilter.java` | 02e69638b266 | Review |
| C24 | M | `docker-compose.yml` | de7ad67d024c | Shared |
| C24 | ?? | `infra/alloy/config.alloy` | 52362de6b943 | Review |
| C24 | ?? | `infra/grafana/dashboards/digital-wallet-logs.json` | d3a29b645292 | Shared |
| C24 | M | `infra/grafana/dashboards/digital-wallet.json` | 486710eb1c64 | Shared |
| C24 | ?? | `infra/grafana/provisioning/datasources/loki.yml` | 0791e5aa542c | Shared |
| C24 | ?? | `infra/loki/loki.yml` | 8b3b024106c7 | Review |
| C24 | M | `infra/prometheus/prometheus.yml` | 53df4ff901e9 | Shared |

### C25

- [x] **Run 25 · 4b27d43 · Section F · 2 paths** — `feat(tracing): link Grafana logs and Jaeger traces`
- **Requires** [C09](#c09), [C24](#c24)
- **Scope** — Wire Jaeger, OTLP environment options, datasource links and P0 runbook. Include the P0 portion of verification tooling.
- **Acceptance** — Use a fresh simulated transfer to follow one trace across HTTP, outbox and listener logs. Check the trace-to-logs return link and export-off startup.
- **Also review** — `docker-compose.yml`, `infra/grafana/dashboards/digital-wallet.json`, `infra/grafana/provisioning/datasources/loki.yml`, `infra/grafana/dashboards/digital-wallet-logs.json`, `scripts/verify-observability.ps1` in the [split guide](#split-guide-for-shared-paths).

```powershell
$traceId = Read-Host 'Recent 32-character transfer trace ID'
.\scripts\verify-observability.ps1 -TransferTrace $traceId
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C25 | ?? | `docs/observability/p0.md` | 32b1a9b446e5 | Review |
| C25 | ?? | `infra/grafana/provisioning/datasources/jaeger.yml` | c7a0c9d52617 | Review |

### C26

- [x] **Run 26 · b1593db · Section F · 9 paths** — `feat(monitoring): add database, Kafka and Redis exporters`
- **Requires** [C07](#c07), [C24](#c24), [C25](#c25)
- **Scope** — Add the overlay, restricted database role, exporter queries and scrape jobs, dashboards and P1 setup instructions.
- **Acceptance** — Verify monitoring access cannot read wallet business tables. Check exporter health, lag recovery and database lock panels on an isolated stack. Include overlay-only config imports.
- **Also review** — `infra/prometheus/prometheus.yml`, `scripts/verify-observability.ps1` in the [split guide](#split-guide-for-shared-paths).

```powershell
$stack = @('-f','docker-compose.yml','-f','docker-compose.monitoring.yml','--profile','app','--profile','observability')
docker compose @stack config --quiet
docker compose @stack ps
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C26 | ?? | `docker-compose.monitoring.yml` | 6a010ac3b586 | Review |
| C26 | ?? | `docs/observability/p1.md` | 6ef1dd697144 | Shared |
| C26 | ?? | `infra/grafana/dashboards/digital-wallet-kafka.json` | dccfa879cc21 | Review |
| C26 | ?? | `infra/grafana/dashboards/digital-wallet-postgres.json` | 9525922b5971 | Review |
| C26 | ?? | `infra/grafana/dashboards/digital-wallet-redis.json` | b2c475006734 | Review |
| C26 | ?? | `infra/postgres/monitoring-role.sql` | 8276358d5584 | Review |
| C26 | ?? | `infra/postgres/queries.yml` | 663d31b1b72c | Review |
| C26 | ?? | `infra/postgres/setup.sh` | d1910dcde6a3 | Review |
| C26 | ?? | `infra/prometheus/monitoring/exporters.jobs.yml` | 4879061b37eb | Review |

### C27

- [x] **Run 27 · 785e3c6 · Section F · 4 paths** — `feat(alerts): validate wallet and dependency alert rules`
- **Requires** [C01](#c01), [C04](#c04), [C07](#c07), [C24](#c24), [C25](#c25), [C26](#c26)
- **Scope** — Ship wallet and dependency alerts, rule fixtures, final verification script and runbook checks. Attach the base rule mount and rule_files configuration with the corresponding files.
- **Acceptance** — Run promtool and overlay checks. Verify alert conditions can fire and recover in isolation. Recheck P0 without the overlay.
- **Also review** — `backend/src/main/resources/application.yml`, `docker-compose.yml`, `infra/prometheus/prometheus.yml`, `infra/grafana/dashboards/digital-wallet.json`, `docs/observability/p1.md` in the [split guide](#split-guide-for-shared-paths).

```powershell
docker compose @stack exec -T prometheus promtool check config /etc/prometheus/prometheus.yml
docker compose @stack exec -T prometheus promtool test rules /etc/prometheus/monitoring/dependencies.test.yml
.\scripts\verify-observability.ps1 -Monitoring -TransferTrace $traceId
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C27 | ?? | `infra/prometheus/alerts.yml` | cd12e694b6c0 | Review |
| C27 | ?? | `infra/prometheus/monitoring/dependencies.rules.yml` | 21abd376fd76 | Review |
| C27 | ?? | `infra/prometheus/monitoring/dependencies.test.yml` | 7af5b160b8d8 | Test |
| C27 | ?? | `scripts/verify-observability.ps1` | 073a419a043b | Shared |

### C28

- [x] **Run 28 · 89c808d · Section G · 6 paths** — `ci(security): scan dependencies, containers and browser responses`
- **Requires** [C12](#c12), [C22](#c22), [C23](#c23)
- **Scope** — Group security workflow, dependency overrides, Docker image hardening, scan suppressions, ZAP configuration and frontend healthcheck.
- **Acceptance** — Inspect every suppression for scope, reason and expiry. Rebuild both images, check IPv4 health and scan the resulting images. Never test against a public target.
- **Also review** — `backend/pom.xml` in the [split guide](#split-guide-for-shared-paths).

```powershell
docker compose --profile app build backend frontend
npm.cmd --prefix frontend audit --audit-level=high
Push-Location backend
try { .\mvnw.cmd -Psecurity verify -DskipTests '-Djacoco.skip=true' } finally { Pop-Location }
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C28 | ?? | `.github/workflows/security.yml` | 84d23b5b3daf | Review |
| C28 | ?? | `.trivyignore` | 0d372da618a3 | Review |
| C28 | ?? | `backend/dependency-check-suppressions.xml` | ad25976913ec | Review |
| C28 | M | `backend/Dockerfile` | 171db6465f90 | Review |
| C28 | M | `frontend/Dockerfile` | e6a26c9d5688 | Review |
| C28 | ?? | `infra/zap/rules.tsv` | 41987ef8901e | Review |

### C29

- [x] **Run 29 · bb0cb11 · Section G · 4 paths** — `ci(quality): align local verification, CI and mutation testing`
- **Requires** [C13](#c13), [C14](#c14), [C15](#c15), [C23](#c23), [C27](#c27), [C28](#c28)
- **Scope** — Wire PIT, build jobs, E2E environment, local gate runner and optional security checks. Keep auth-rate overrides restricted to tests.
- **Acceptance** — Run clean installs, review CI path filters and inspect mutation and coverage reports. Confirm local verification returns a failing exit code for a failed gate.
- **Also review** — `backend/pom.xml`, `backend/src/main/resources/application.yml`, `docker-compose.yml` in the [split guide](#split-guide-for-shared-paths).

```powershell
Push-Location backend
try { .\mvnw.cmd -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage } finally { Pop-Location }
.\scripts\verify-all.ps1 -CleanInstall
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C29 | M | `.github/workflows/backend-ci.yml` | 0693530392c3 | Review |
| C29 | M | `.github/workflows/e2e.yml` | 173f9e4c021c | Review |
| C29 | M | `.github/workflows/frontend-ci.yml` | ecc7abb3ed33 | Review |
| C29 | ?? | `scripts/verify-all.ps1` | 37e9d9f9518c | Review |

### C30

- [x] **Run 30 · 2962a83 · Section G · 5 paths** — `chore(ops): add local startup and isolated backup restore checks`
- **Requires** [C11](#c11), [C12](#c12), [C24](#c24)
- **Scope** — Include the backup ignore rule, local launcher, dump and restore scripts, and the Testcontainers drill.
- **Acceptance** — Parse scripts before running. Check row counts and ledger invariants on a fresh target. Never restore over the working wallet database or commit backup files.

```powershell
Push-Location backend
try { .\mvnw.cmd "-Dtest=BackupRestoreDrillIntegrationTest" test } finally { Pop-Location }
foreach ($file in 'backup-db','restore-db','start-dev') {
    $tokens = $null
    $errors = $null
    [void][System.Management.Automation.Language.Parser]::ParseFile((Resolve-Path "scripts/$file.ps1").Path, [ref]$tokens, [ref]$errors)
    if ($errors) { throw $errors }
}
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C30 | M | `.gitignore` | 2a4d539be488 | Review |
| C30 | ?? | `backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java` | da565b0dafbb | Test |
| C30 | ?? | `scripts/backup-db.ps1` | c16ad5e89c50 | Review |
| C30 | ?? | `scripts/restore-db.ps1` | 71e5216f178f | Review |
| C30 | ?? | `scripts/start-dev.ps1` | bb1d2ba4deb2 | Review |

### C31

- [x] **Run 31 · 0866de3 · Section G · 3 paths** — `test(k6): cover OTP and idempotent transfer load scenarios`
- **Requires** [C03](#c03), [C06](#c06), [C12](#c12), [C30](#c30)
- **Scope** — Update the workload, instructions and recorded results as one unit.
- **Acceptance** — Review endpoint and seed assumptions, then run only against a disposable seeded dev instance. Separate historical figures from any fresh results and check ledger reconciliation after load.

```powershell
k6 inspect k6/wallet-load-test.js
k6 run -e BASE_URL=http://localhost:8080 k6/wallet-load-test.js
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C31 | M | `k6/README.md` | 7f3c0c5ebf53 | Review |
| C31 | ?? | `k6/RESULTS.md` | 9c143969d882 | Review |
| C31 | M | `k6/wallet-load-test.js` | 7a99de7e582b | Review |

### C32

- [x] **Run 32 · this documentation commit · Section H · 10 paths** — `docs: explain architecture, schema, operations and transfer delivery`
- **Requires** [C14](#c14), [C15](#c15), [C23](#c23), [C27](#c27), [C29](#c29), [C30](#c30), [C31](#c31)
- **Scope** — Publish the README and six SVGs. Reconcile progress and local handoff references against actual commits. Review the two conditional paths separately.
- **Acceptance** — Render the diagrams and inspect links, onboarding commands, migrations and verification claims. Recheck that the final diff contains only intended paths.

```powershell
Get-ChildItem docs/architecture/*.svg | ForEach-Object { [xml](Get-Content -Raw -LiteralPath $_.FullName) | Out-Null }
git diff --check 67b302f --
git status --short --untracked-files=all
```

| Owner | Git | Path | SHA-256 prefix | Review |
| --- | --- | --- | --- | --- |
| C32 | ?? | `.claude/launch.json` | 7de7c1b62a17 | HOLD |
| C32 | ?? | `docs/architecture/angular.svg` | bf7b756d1d89 | Render |
| C32 | ?? | `docs/architecture/clean-architecture.svg` | d26f5b1d55f2 | Render |
| C32 | ?? | `docs/architecture/postgresql-erd.svg` | 8b5c37b526f6 | Render |
| C32 | ?? | `docs/architecture/spring-boot.svg` | 624affa10199 | Render |
| C32 | ?? | `docs/architecture/system-overview.svg` | dd2d974a4853 | Render |
| C32 | ?? | `docs/architecture/transfer-sequence.svg` | 17a5d9e14836 | Render |
| C32 | M | `PROGRESS.md` | ec3e0822473e | Shared |
| C32 | M | `README.md` | 56bb20a7a574 | Shared |
| C32 | ?? | `STEP_15_HANDOFF.md` | 7594845c121b | HOLD |

## Snapshot check

Run this **before any future staging** in PowerShell 7 from the repository root. It reads Git status and the manifest. It ignores only this new plan, checks both missing and unexpected paths, and compares the first 12 hexadecimal digits of each working file's raw SHA-256. Line-ending conversions change raw bytes and merit review. Deleted files are checked by status. After the first planned commit the baseline will differ by design.

```powershell
$ErrorActionPreference = 'Stop'
$base = git rev-parse HEAD
if ($base -ne '67b302fb293985ea5d9523534492e9f7c081478d') { throw 'HEAD changed' }
$branch = git branch --show-current
if ($branch -ne 'codex/observability-stack') { throw 'Branch changed' }
git diff --cached --quiet
if ($LASTEXITCODE -ne 0) { throw 'Index differs from HEAD' }
$rows = @(Get-Content -LiteralPath COMMIT_PLAN.md | Where-Object { $_ -match '^\| C\d{2} \| (M|D|\?\?) \|' })
if ($rows.Count -ne 467) { throw 'Expected 467 manifest rows' }
$expected = foreach ($row in $rows) {
    $cells = $row.Split('|')
    $state = $cells[2].Trim()
    $file = $cells[3].Trim().Trim([char]96)
    $digest = $cells[4].Trim()
    if ($state -ne 'D') {
        $actual = (Get-FileHash -Algorithm SHA256 -LiteralPath $file).Hash.Substring(0,12).ToLowerInvariant()
        if ($actual -ne $digest) { throw "Contents changed in $file" }
    }
    "$state $file"
}
if (($expected | Sort-Object -Unique).Count -ne 467) { throw 'Duplicate inventory entry' }
$current = @(git -c core.quotepath=false status --porcelain=v1 --untracked-files=all | Where-Object { $_ -ne '?? COMMIT_PLAN.md' } | ForEach-Object { $_.TrimStart() })
if ($LASTEXITCODE) { throw 'Git status failed' }
$drift = Compare-Object -ReferenceObject $expected -DifferenceObject $current -CaseSensitive
if ($drift) { $drift | Format-Table; throw 'Reconcile the manifest before proceeding' }
Write-Output '467 paths match the planning snapshot. Index unchanged.'
```

## Future review checklist

- [ ] Before starting, preserve the original tracked diff **and** the untracked files in a private backup outside the repository. Verify the backup includes the two holds. A normal Git diff omits new files.
- [ ] For each ID, compare the proposed patch with its path list and the shared-file notes. Review generated-file provenance, deletions and secrets. Run the focused checks and relevant full gates on the isolated candidate. Record the actual command, exit status and evidence beside that ID.
- [ ] If an intermediate slice cannot build, move its missing dependency earlier or merge the dependent changes. Update ownership and dependencies before continuing. Never bypass a broken intermediate state using unrelated uncommitted files.
- [ ] Recheck the final aggregate against the baseline and the original working contents. Account for any intentional exclusions and document the reason. Review remaining local files without discarding them.
- [ ] Confirm all four new migrations run in order, money replay and rollback behavior are unchanged, contract checks agree, and both locale builds and monitoring profiles work. Reconcile historical test counts with actual results before editing progress claims.
- [ ] Keep publishing, branch changes and any remote review separate from local commit approval.
