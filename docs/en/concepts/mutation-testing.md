# PIT mutation testing

**English** · [ภาษาไทย](../../th/concepts/mutation-testing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Quality and coverage

## Would the tests notice if a business rule changed?

PIT creates altered versions of selected compiled classes and runs relevant tests against them. A mutation is killed when a test detects the change. A survivor deserves inspection because the changed behavior may be untested or equivalent for valid inputs.

```mermaid
flowchart TD
    N0["Selected Java classes"] --> N1["Create small mutation"] --> N2["Run relevant tests"]
    N2 --> N3["Test detects change"] --> N4["Killed"]
    N2 --> N5["Tests still pass"] --> N6["Review survivor"]
    N2 --> N7["No covering test"] --> N8["Coverage gap"]
```

## How the wallet implements it

[pom.xml · L352–365](../../../backend/pom.xml#L352-L365)

```xml
<targetClasses>
	<param>com.example.wallet.shared.application.usecase.RequestHashUtil</param>
	<param>com.example.wallet.payment.application.usecase.TopupUseCase</param>
	<param>com.example.wallet.ledger.application.usecase.LedgerPostingService</param>
	<param>com.example.wallet.transfer.application.usecase.DailyTransferLimitPolicy</param>
	<param>com.example.wallet.identity.application.usecase.StepUpPolicy</param>
	<param>com.example.wallet.risk.application.usecase.RiskAlertUseCase</param>
	<param>com.example.wallet.identity.application.usecase.RefreshTokenUseCase</param>
	<param>com.example.wallet.identity.domain.model.IdleLimit</param>
	<param>com.example.wallet.interbank.application.usecase.SettleBankTransfersUseCase</param>
	<param>com.example.wallet.shared.application.usecase.BatchDelete</param>
	<param>com.example.wallet.transfer.application.usecase.PurgeTransferOtpUseCase</param>
	<param>com.example.wallet.identity.application.usecase.PurgeMfaChallengesUseCase</param>
	<param>com.example.wallet.transfer.api.DailyLimitStatus</param>
```

The target list includes ledger posting, daily limits and refresh logic. The [test selection](../../../backend/pom.xml#L371-L383) focuses on unit-test packages. A score here applies to the selected code and cannot be read as coverage of the whole monorepo.

[backend-ci.yml · L41–52](../../../.github/workflows/backend-ci.yml#L41-L52)

```yaml
# Mutation testing of money / security logic (unit tests only; fails below pitest.mutationThreshold).
- name: Mutation testing (PIT)
  run: ./mvnw -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage

- name: Upload PIT report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: pit-report
    path: backend/target/pit-reports
    retention-days: 7
    if-no-files-found: ignore
```

Backend CI invokes the mutation profile separately and retains the report for seven days when available. The [configured threshold](../../../backend/pom.xml#L43-L44) is 85%. The [PIT plugin](../../../backend/pom.xml#L411-L417) emits HTML and XML and applies that threshold.

## What to check

Consider changing a comparison so the exact remaining limit is rejected. [The one-satang boundary test](../../../backend/src/test/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicyTest.java#L64-L74) should detect it. Run `.\mvnw.cmd -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage` in `backend/` and open `target/pit-reports/index.html`.

---

Previous · [JaCoCo and LCOV coverage](coverage.md) · Next · [SonarQube Cloud and quality gates](sonarqube.md)
