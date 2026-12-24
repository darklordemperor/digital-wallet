# HttpClient query parameters

**English** · [ภาษาไทย](../../th/concepts/http-client.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular HTTP data access

## How does Angular ask for a particular set of saved recipients?

The autocomplete searches the signed-in customer’s own saved recipients. Angular builds query parameters for the text, page size and optional bank selection. This lookup has a different purpose from resolving a recipient for a payment.

```mermaid
flowchart TD
    N0["Search text and bank"] --> N1["Build HttpParams"] --> N2["Saved recipients GET"] --> N3["Typed response"]
    N4["Payment recipient"] --> N5["Lookup POST"] --> N6["Recipient preview"]
```

## How the wallet implements it

[recipient-api.service.ts · L32–39](../../../frontend/src/app/core/api/recipient-api.service.ts#L32-L39)

```typescript
/** Autocomplete over the caller's own saved recipients (never a system-wide lookup). */
searchSaved(query: string, bankCode: string, limit = 8): Observable<SavedRecipient[]> {
  let params = new HttpParams().set('q', query).set('limit', String(limit));
  if (bankCode) {
    params = params.set('bankCode', bankCode);
  }
  return this.http.get<SavedRecipient[]>('/api/v1/recipients/saved', { params });
}
```

HttpParams is immutable. The bank filter must assign the returned instance back to params. Without that assignment the outgoing request would keep only the original search text and limit.

[recipient-api.service.ts · L24–30](../../../frontend/src/app/core/api/recipient-api.service.ts#L24-L30)

```typescript
lookup(recipient: RecipientInput): Observable<RecipientPreview> {
  return this.http.post<RecipientPreview>('/api/v1/recipients/lookup', clean(recipient));
}

listSaved(): Observable<SavedRecipient[]> {
  return this.http.get<SavedRecipient[]>('/api/v1/recipients/saved');
}
```

A lookup sends a structured body to a separate endpoint. A plain saved-recipient list uses a GET without search parameters. Angular’s response type describes the expected shape at compile time. It does not validate unexpected server data at runtime.

## What to check

Inspect a saved-recipient search with and without a bank selected. Compare the requested URL with [the RxJS search flow](rxjs.md). Changing the bank should change the query even when the text is unchanged.

---

Previous · [Structural directives and effects](role-directive.md) · Next · [Sharing HTTP results with shareReplay](observable-sharing.md)
