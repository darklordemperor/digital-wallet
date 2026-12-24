# Reactive Forms and typed controls

**English** · [ภาษาไทย](../../th/concepts/reactive-forms.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Forms and component communication

## Where does Angular remember an unfinished transfer amount?

A reactive form gives each field a control with a value and validation state. The transfer screen groups amount and note together because both describe one instruction. A blank amount and a blank note have different meanings.

```mermaid
flowchart TD
    N0["Transfer form"] --> N1["Amount control"] --> N2["Required and minimum 0.01"]
    N0 --> N3["Note control"] --> N4["Optional up to 255 characters"]
    N1 --> N5["Form status"]
    N3 --> N5
```

## How the wallet implements it

[transfer.component.ts · L296–299](../../../frontend/src/app/features/transfer/transfer.component.ts#L296-L299)

```typescript
protected readonly form = this.fb.group({
  amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
  note: this.fb.nonNullable.control('', [Validators.maxLength(255)]),
});
```

The amount starts as null and can become a number. A required check catches a missing amount and the minimum catches zero or negative values. The non-nullable note starts as an empty string. Its length rule still applies when a note is supplied.

[login.component.ts · L236–239](../../../frontend/src/app/features/auth/login.component.ts#L236-L239)

```typescript
protected readonly form = this.fb.nonNullable.group({
  email: ['', [Validators.required, Validators.email]],
  password: ['', [Validators.required]],
});
```

The login form uses a non-nullable group because both fields start as strings. The email control combines required and email checks. FormBuilder lets these rules live next to the initial field values.

## What to check

Compare the [login submission](form-validation.md) with the transfer amount rule. A valid local form does not establish sufficient funds, a valid recipient or server authorization.

---

Previous · [Component lifecycle and cleanup](lifecycle.md) · Next · [Validation and submission state](form-validation.md)
