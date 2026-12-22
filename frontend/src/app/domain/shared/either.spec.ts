import { firstValueFrom, of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { foldOrThrow, left, right } from './either';

describe('Either', () => {
  it('folds a Right into the success branch and a Left into the failure branch', () => {
    expect(
      right<number, string>(2).fold(
        (l) => `fail ${l}`,
        (r) => `ok ${r}`,
      ),
    ).toBe('ok 2');
    expect(
      left<string, number>('boom').fold(
        (l) => `fail ${l}`,
        (r) => `ok ${r}`,
      ),
    ).toBe('fail boom');
    expect(right(1).isRight).toBe(true);
    expect(left('x').isLeft).toBe(true);
  });

  it('foldOrThrow emits the success value or errors with the failure', async () => {
    await expect(firstValueFrom(of(right<number, Error>(5)).pipe(foldOrThrow()))).resolves.toBe(5);
    const failure = new Error('declined');
    await expect(firstValueFrom(of(left<Error, number>(failure)).pipe(foldOrThrow()))).rejects.toBe(
      failure,
    );
  });
});
