import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Either } from '../../domain/shared/either';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { AccountApiService } from '../../core/api/account-api.service';
import {
  MfaSetupEntity,
  MfaStatusEntity,
  PasskeyEntity,
  SessionEntity,
  UpdateProfileRequest,
  UserProfileEntity,
} from '../../domain/entities/account/account.entity';
import { AccountRepository } from '../../domain/repositories/account.repository';
import {
  toMfaSetupEntity,
  toMfaStatusEntity,
  toPasskeyEntity,
  toSessionEntity,
  toUserProfileEntity,
} from './account.repository.mapper';
import { toEither, toVoid } from './to-either';

/** `AccountRepository` over the REST API. */
@Injectable()
export class AccountRepositoryImpl extends AccountRepository {
  private readonly api = inject(AccountApiService);

  getProfile(): Observable<Either<FailureEntity, UserProfileEntity>> {
    return this.api.getProfile().pipe(toEither(toUserProfileEntity));
  }

  updateProfile(
    request: UpdateProfileRequest,
  ): Observable<Either<FailureEntity, UserProfileEntity>> {
    return this.api.updateProfile({ ...request }).pipe(toEither(toUserProfileEntity));
  }

  changePassword(
    currentPassword: string,
    newPassword: string,
  ): Observable<Either<FailureEntity, void>> {
    return this.api.changePassword(currentPassword, newPassword).pipe(toEither(toVoid));
  }

  sendEmailVerification(): Observable<Either<FailureEntity, void>> {
    return this.api.sendEmailVerification().pipe(toEither(toVoid));
  }

  sessions(): Observable<Either<FailureEntity, readonly SessionEntity[]>> {
    return this.api.sessions().pipe(toEither((list) => list.map(toSessionEntity)));
  }

  endSession(id: string): Observable<Either<FailureEntity, void>> {
    return this.api.endSession(id).pipe(toEither(toVoid));
  }

  endOtherSessions(): Observable<Either<FailureEntity, void>> {
    return this.api.endOtherSessions().pipe(toEither(toVoid));
  }

  passkeys(): Observable<Either<FailureEntity, readonly PasskeyEntity[]>> {
    return this.api.passkeys().pipe(toEither((list) => list.map(toPasskeyEntity)));
  }

  addPasskey(password: string, name: string): Observable<Either<FailureEntity, void>> {
    return this.api.addPasskey(password, name).pipe(toEither(toVoid));
  }

  removePasskey(id: string): Observable<Either<FailureEntity, void>> {
    return this.api.removePasskey(id).pipe(toEither(toVoid));
  }

  mfaStatus(): Observable<Either<FailureEntity, MfaStatusEntity>> {
    return this.api.mfaStatus().pipe(toEither(toMfaStatusEntity));
  }

  mfaSetup(): Observable<Either<FailureEntity, MfaSetupEntity>> {
    return this.api.mfaSetup().pipe(toEither(toMfaSetupEntity));
  }

  mfaEnable(
    code: string,
  ): Observable<Either<FailureEntity, { readonly recoveryCodes: readonly string[] }>> {
    return this.api
      .mfaEnable(code)
      .pipe(toEither((res) => ({ recoveryCodes: [...res.recoveryCodes] })));
  }

  mfaDisable(password: string, code: string): Observable<Either<FailureEntity, void>> {
    return this.api.mfaDisable(password, code).pipe(toEither(toVoid));
  }
}
