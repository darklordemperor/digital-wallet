import { OperatorFunction, map } from 'rxjs';

/**
 * Result of a repository call, like dartz `Either` in the AIS Flutter modules: Left = failure,
 * Right = success. Repositories and use cases never error their Observable; they emit an Either.
 */
export class Either<L, R> {
  private constructor(
    private readonly side: 'left' | 'right',
    private readonly value: L | R,
  ) {}

  static left<L, R = never>(value: L): Either<L, R> {
    return new Either<L, R>('left', value);
  }

  static right<R, L = never>(value: R): Either<L, R> {
    return new Either<L, R>('right', value);
  }

  get isLeft(): boolean {
    return this.side === 'left';
  }

  get isRight(): boolean {
    return this.side === 'right';
  }

  fold<T>(onLeft: (left: L) => T, onRight: (right: R) => T): T {
    return this.side === 'left' ? onLeft(this.value as L) : onRight(this.value as R);
  }
}

export const left = Either.left;
export const right = Either.right;

/**
 * Adapter step (AIS `result.fold((failure) => throw ..., (success) => success)`): unwraps the Either and
 * turns a Left into an Observable error carrying the failure, so callers keep their `error:` callbacks.
 */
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
