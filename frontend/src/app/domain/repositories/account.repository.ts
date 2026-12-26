import { Observable } from 'rxjs';
import { Either } from '../shared/either';
import { FailureEntity } from '../shared/failure.entity';
import {
  MfaSetupEntity,
  MfaStatusEntity,
  PasskeyEntity,
  SessionEntity,
  UpdateProfileRequest,
  UserProfileEntity,
} from '../entities/account/account.entity';

/** Profile, password and two-factor authentication. Bound to `AccountRepositoryImpl`. */
export abstract class AccountRepository {
  abstract getProfile(): Observable<Either<FailureEntity, UserProfileEntity>>;

  abstract updateProfile(
    request: UpdateProfileRequest,
  ): Observable<Either<FailureEntity, UserProfileEntity>>;

  abstract changePassword(
    currentPassword: string,
    newPassword: string,
  ): Observable<Either<FailureEntity, void>>;

  abstract sendEmailVerification(): Observable<Either<FailureEntity, void>>;

  abstract sessions(): Observable<Either<FailureEntity, readonly SessionEntity[]>>;

  abstract endSession(id: string): Observable<Either<FailureEntity, void>>;

  abstract endOtherSessions(): Observable<Either<FailureEntity, void>>;

  abstract passkeys(): Observable<Either<FailureEntity, readonly PasskeyEntity[]>>;

  abstract addPasskey(password: string, name: string): Observable<Either<FailureEntity, void>>;

  abstract removePasskey(id: string): Observable<Either<FailureEntity, void>>;

  abstract mfaStatus(): Observable<Either<FailureEntity, MfaStatusEntity>>;

  abstract mfaSetup(): Observable<Either<FailureEntity, MfaSetupEntity>>;

  abstract mfaEnable(
    code: string,
  ): Observable<Either<FailureEntity, { readonly recoveryCodes: readonly string[] }>>;

  abstract mfaDisable(password: string, code: string): Observable<Either<FailureEntity, void>>;
}
