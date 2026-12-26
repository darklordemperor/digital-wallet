# Validation and submission state

**English** · [ภาษาไทย](../../th/concepts/form-validation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Forms and component communication

## Why does a blank email show an error only after interaction?

A field can be invalid from the moment a form appears. Showing every error immediately would distract a customer who has not typed yet. The login screen checks both validity and whether the field has been touched.

```mermaid
flowchart TD
    N0["Login form"] --> N1["Submit"]
    N1 --> N2["Invalid"] --> N3["Mark all touched"] --> N4["Display field messages"]
    N1 --> N5["Valid"] --> N6["Set busy flag"] --> N7["Send login request"]
```

## How the wallet implements it

[login.component.ts · L161–171](../../../frontend/src/app/features/auth/login.component.ts#L161-L171)

```typescript
  id="login-email"
  type="email"
  formControlName="email"
  autocomplete="email"
  class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
/>
@if (form.controls.email.touched && form.controls.email.invalid) {
  <p class="mt-1 text-xs text-red-600" i18n="@@login.enter-a-valid-email-address">
    Enter a valid email address.
  </p>
}
```

The formControlName connects the input to the email control. The template shows the message only when that control is touched and invalid. The translation ID keeps the English and Thai messages tied to the same condition.

[login.component.ts · L316–324](../../../frontend/src/app/features/auth/login.component.ts#L316-L324)

```typescript
protected onSubmit(): void {
  if (this.form.invalid) {
    this.form.markAllAsTouched();
    return;
  }
  this.submitting.set(true);
  this.errorMessage.set(null);

  const { email, password } = this.form.getRawValue();
```

If any field is invalid, the handler marks every field touched and exits before sending the request. A valid submission sets the busy flag, clears the previous error and reads the current values.

## What to check

Open /auth/login and submit a blank form. The validation message should become visible without a login API call. Repeat at /th/auth/login to check [the translation](angular-i18n.md).

---

Previous · [Reactive Forms and typed controls](reactive-forms.md) · Next · [Form changes and silent restoration](form-events.md)
