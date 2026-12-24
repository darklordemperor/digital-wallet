# OWASP ZAP baseline and runtime checks

**English** · [ภาษาไทย](../../th/concepts/zap-baseline.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Security checks

## Why inspect HTTP responses after building the application?

The local Compose stack serves real responses through the frontend proxy. The ZAP baseline step evaluates the responses it observes. This can reveal a missing browser-facing header that a dependency inventory would never describe.

```mermaid
flowchart TD
    N0["Temporary frontend"] --> N1["Observed HTTP responses"] --> N2["Baseline policy"]
    N2 --> N3["Warning only"] --> N4["Report available"]
    N2 --> N5["Blocking finding"] --> N6["Fail job"]
    N2 --> N7["Execution error"] --> N6
```

## How the wallet implements it

[rules.tsv · L2–8](../../../infra/zap/rules.tsv#L2-L8)

```text
10020	FAIL	(Missing anti-clickjacking header: nginx sends X-Frame-Options)
10021	FAIL	(X-Content-Type-Options missing: nginx sends nosniff)
10038	FAIL	(Content Security Policy header not set: nginx sends a CSP)
10037	FAIL	(Server leaks X-Powered-By)
10036	FAIL	(Server leaks version: server_tokens off)
10063	WARN	(Permissions-Policy header)
10035	IGNORE	(Strict-Transport-Security: local stack is plain HTTP; TLS terminates in front of nginx in production)
```

The project assigns blocking status to selected header findings. It treats the Permissions-Policy finding as a warning. The HSTS exception is documented for the plain-HTTP local stack. This exception supplies no evidence about a deployed TLS configuration.

[security.yml · L138–147](../../../.github/workflows/security.yml#L138-L147)

```yaml
    code=$?
    echo "ZAP exit code $code (0 clean, 2 warnings only, 1 FAIL rule hit)"
    if [ "$code" -ne 0 ] && [ "$code" -ne 2 ]; then exit 1; fi
- name: Upload ZAP report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: zap-report
    path: zap/zap-report.*
    if-no-files-found: ignore
```

The workflow accepts clean and warning-only results. Other exit codes fail the step. It attempts to upload HTML and JSON evidence when available. The preceding image step can stop the job before the baseline starts.

## What to check

When reviewing the run, distinguish a policy failure from a scanner execution error. A baseline result only describes observed responses. The workflow does not establish coverage of every authenticated screen or business operation.

---

Previous · [OWASP Dependency-Check](dependency-check.md) · Next · [Flyway versioned migrations](flyway.md)
