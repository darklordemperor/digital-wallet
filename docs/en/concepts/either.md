# Mapping HTTP failures with Either

**English** · [ภาษาไทย](../../th/concepts/either.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · HTTP and error handling

## How can a screen handle a failed lookup without depending on Angular HTTP types?

The data adapter converts an HTTP result into a value with two possibilities. The right side carries an application entity. The left side carries a failure the domain can describe. A facade decides how to expose that result to its caller.

```mermaid
flowchart TD
    N0["HTTP response"] --> N1["Data adapter"]
    N1 --> N2["Successful DTO"] --> N3["Right entity"]
    N1 --> N4["HTTP error"] --> N5["Left failure"]
    N3 --> N6["Facade"]
    N5 --> N6
```

## How the wallet implements it

[to-either.ts · L13–25](../../../frontend/src/app/data/repositories/to-either.ts#L13-L25)

```typescript
export function toEither<TDto, TEntity>(
  mapper: (dto: TDto) => TEntity,
): OperatorFunction<TDto, Either<FailureEntity, TEntity>> {
  return (source) =>
    source.pipe(
      map((dto) => right<TEntity, FailureEntity>(mapper(dto))),
      catchError((err: unknown) =>
        err instanceof HttpErrorResponse
          ? of(left<FailureEntity, TEntity>(toFailureEntity(err)))
          : throwError(() => err),
      ),
    );
}
```

The mapper transforms a successful data transfer object before wrapping it. An HttpErrorResponse becomes a failure value. Unexpected exceptions are rethrown, so a programming error in a mapper is not silently converted into an ordinary server rejection.

[either.ts · L41–50](../../../frontend/src/app/domain/shared/either.ts#L41-L50)

```typescript
export function foldOrThrow<L, R>(): OperatorFunction<Either<L, R>, R> {
  return map((result) =>
    result.fold(
      (failure) => {
        throw failure;
      },
      (success) => success,
    ),
  );
}
```

The foldOrThrow operator converts a left value into an observable error at the facade boundary and returns the right value on success. This is why a screen can use a normal subscription with next and error callbacks.

## What to check

Compare [the transfer repository](../../../frontend/src/app/data/repositories/transfer.repository.impl.ts#L42-L48) with [its facade](../../../frontend/src/app/features/transfer/data-access/transfer.facade.ts#L77-L79). When debugging, identify which side of this conversion you are testing before choosing whether a mock should emit a value or throw.

---

Previous · [HTTP error reporting and connectivity](http-errors.md) · Next · [Authenticated SSE in the browser](angular-stream-client.md)
