import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  MfaSetupEntity,
  MfaStatusEntity,
  PasskeyEntity,
  SessionEntity,
  UpdateProfileRequest,
  UserProfileEntity,
} from '../../../domain/entities/account/account.entity';
import { foldOrThrow } from '../../../domain/shared/either';
import { AddPasskeyUseCase } from '../../../domain/usecases/account/add-passkey.use-case';
import { ChangePasswordUseCase } from '../../../domain/usecases/account/change-password.use-case';
import { DisableMfaUseCase } from '../../../domain/usecases/account/disable-mfa.use-case';
import { EnableMfaUseCase } from '../../../domain/usecases/account/enable-mfa.use-case';
import { EndSessionUseCase } from '../../../domain/usecases/account/end-session.use-case';
import { ListPasskeysUseCase } from '../../../domain/usecases/account/list-passkeys.use-case';
import { ListSessionsUseCase } from '../../../domain/usecases/account/list-sessions.use-case';
import { RemovePasskeyUseCase } from '../../../domain/usecases/account/remove-passkey.use-case';
import { SendEmailVerificationUseCase } from '../../../domain/usecases/account/send-email-verification.use-case';
import { StartMfaSetupUseCase } from '../../../domain/usecases/account/start-mfa-setup.use-case';
import { UpdateProfileUseCase } from '../../../domain/usecases/account/update-profile.use-case';
import { ViewMfaStatusUseCase } from '../../../domain/usecases/account/view-mfa-status.use-case';
import { ViewProfileUseCase } from '../../../domain/usecases/account/view-profile.use-case';

/** Adapter of the account page: profile, password and two-factor authentication. */
@Injectable({ providedIn: 'root' })
export class AccountFacade {
  private readonly viewProfile = inject(ViewProfileUseCase);
  private readonly updateProfileUseCase = inject(UpdateProfileUseCase);
  private readonly changePasswordUseCase = inject(ChangePasswordUseCase);
  private readonly viewMfaStatus = inject(ViewMfaStatusUseCase);
  private readonly sendVerification = inject(SendEmailVerificationUseCase);
  private readonly listSessions = inject(ListSessionsUseCase);
  private readonly endSessionUseCase = inject(EndSessionUseCase);
  private readonly listPasskeys = inject(ListPasskeysUseCase);
  private readonly addPasskeyUseCase = inject(AddPasskeyUseCase);
  private readonly removePasskeyUseCase = inject(RemovePasskeyUseCase);
  private readonly startMfaSetup = inject(StartMfaSetupUseCase);
  private readonly enableMfa = inject(EnableMfaUseCase);
  private readonly disableMfa = inject(DisableMfaUseCase);

  getProfile(): Observable<UserProfileEntity> {
    return this.viewProfile.execute().pipe(foldOrThrow());
  }

  updateProfile(payload: UpdateProfileRequest): Observable<UserProfileEntity> {
    return this.updateProfileUseCase.execute({ profile: payload }).pipe(foldOrThrow());
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.changePasswordUseCase.execute({ currentPassword, newPassword }).pipe(foldOrThrow());
  }

  sendEmailVerification(): Observable<void> {
    return this.sendVerification.execute().pipe(foldOrThrow());
  }

  sessions(): Observable<readonly SessionEntity[]> {
    return this.listSessions.execute().pipe(foldOrThrow());
  }

  /** Null: all other devices. */
  endSession(id: string | null): Observable<void> {
    return this.endSessionUseCase.execute({ id }).pipe(foldOrThrow());
  }

  passkeys(): Observable<readonly PasskeyEntity[]> {
    return this.listPasskeys.execute().pipe(foldOrThrow());
  }

  addPasskey(password: string, name: string): Observable<void> {
    return this.addPasskeyUseCase.execute({ password, name }).pipe(foldOrThrow());
  }

  removePasskey(id: string): Observable<void> {
    return this.removePasskeyUseCase.execute({ id }).pipe(foldOrThrow());
  }

  mfaStatus(): Observable<MfaStatusEntity> {
    return this.viewMfaStatus.execute().pipe(foldOrThrow());
  }

  mfaSetup(): Observable<MfaSetupEntity> {
    return this.startMfaSetup.execute().pipe(foldOrThrow());
  }

  mfaEnable(code: string): Observable<{ readonly recoveryCodes: readonly string[] }> {
    return this.enableMfa.execute({ code }).pipe(foldOrThrow());
  }

  mfaDisable(password: string, code: string): Observable<void> {
    return this.disableMfa.execute({ password, code }).pipe(foldOrThrow());
  }
}
