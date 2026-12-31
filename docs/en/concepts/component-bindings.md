# Signal inputs, outputs and two-way binding

**English** · [ภาษาไทย](../../th/concepts/component-bindings.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Forms and component communication

## Who decides what happens when a customer presses Confirm?

The OTP dialog displays information supplied by the transfer page. It lets the customer edit a code and reports actions such as resending or confirming. The parent keeps responsibility for the payment request.

```mermaid
flowchart TD
    N0["Parent state"] --> N1["Input signals"] --> N2["OTP dialog"]
    N2 --> N3["Editable code model"] --> N4["Parent code signal"]
    N2 --> N5["Confirm output"] --> N6["Parent submits"]
```

## How the wallet implements it

[transfer-otp-modal.component.ts · L174–190](../../../frontend/src/app/features/transfer/ui/transfer-otp-modal.component.ts#L174-L190)

```typescript
readonly otpInfo = input<TransferOtpEntity | null>(null);
readonly errorMessage = input<string | null>(null);
readonly submitting = input(false);
readonly sendingOtp = input(false);
/** The mock email shown inline when the user asks to view it. */
readonly mail = input<MockEmailEntity | null>(null);
readonly needsCode = input(true);
/** The last attempt may or may not have moved money: the button re-sends the same request. */
readonly outcomeUnknown = input(false);

readonly otp = model('');

readonly closed = output<void>();
readonly mailToggled = output<void>();
readonly resendRequested = output<void>();
readonly codeUsed = output<string>();
readonly confirmRequested = output<void>();
```

The dialog uses input for values it receives, model for the editable code and output for events. The typed codeUsed event carries a string, while confirmRequested only announces that the user pressed the button.

[transfer.component.ts · L136–150](../../../frontend/src/app/features/transfer/transfer.component.ts#L136-L150)

```typescript
<app-transfer-otp-modal
  [otpInfo]="otp.info()"
  [errorMessage]="errorMessage()"
  [submitting]="submitting()"
  [sendingOtp]="otp.sending()"
  [mail]="otp.mail()"
  [needsCode]="otp.needsCode()"
  [outcomeUnknown]="outcomeUnknown()"
  [(otp)]="otp.code"
  (closed)="otp.close()"
  (mailToggled)="otp.toggleMail()"
  (resendRequested)="requestOtp()"
  (codeUsed)="otp.use($event)"
  (confirmRequested)="confirmTransfer()"
/>
```

Square brackets pass values down. Parentheses listen to events. The combined OTP binding lets child edits update the parent signal. The parent chooses whether to close, request another code or submit the transfer.

## What to check

Trace confirmRequested from [the button](../../../frontend/src/app/features/transfer/ui/transfer-otp-modal.component.ts#L157) to confirmTransfer in the parent. The child can be tested with supplied inputs and event assertions without moving any money.

---

Previous · [In-memory transfer drafts](transfer-draft.md) · Next · [Structural directives and effects](role-directive.md)
