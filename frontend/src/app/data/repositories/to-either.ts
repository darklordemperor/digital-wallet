import { HttpErrorResponse } from '@angular/common/http';
import { OperatorFunction, catchError, map, of, throwError } from 'rxjs';
import { toFailureEntity } from '../../core/errors/http-error';
import { Either, left, right } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';

/**
 * RepositoryImpl step (AIS `try { Right(Entity.fromJson(...)) } on CoreNetworkHttpStatusException { Left(...) }`):
 * maps the DTO to the entity and an HTTP error to a [FailureEntity]. Any other error is a programming
 * mistake (for example a broken mapper) and is re-thrown, so it reaches the global error handler instead of
 * being shown to the user as a business failure.
 */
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

/** For calls whose success carries no data (DELETE, mark as read, ...). */
export const toVoid = (): void => undefined;

/**
 * Drops trailing `undefined` arguments before calling an API method with optional parameters, so the call
 * keeps the arity the caller meant (`searchSaved('ma', '')`, not `searchSaved('ma', '', undefined)`) and the
 * API's own defaults apply.
 */
export function withoutTrailingUndefined<T extends unknown[]>(...args: T): T {
  const trimmed = [...args];
  while (trimmed.length > 0 && trimmed[trimmed.length - 1] === undefined) {
    trimmed.pop();
  }
  return trimmed as T;
}
