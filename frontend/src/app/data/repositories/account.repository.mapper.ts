import {
  MfaSetup,
  MfaStatus,
  PasskeyInfo,
  SignedInDevice,
  UserProfile,
} from '../../core/models/wallet.models';
import {
  MfaSetupEntity,
  MfaStatusEntity,
  PasskeyEntity,
  SessionEntity,
  UserProfileEntity,
} from '../../domain/entities/account/account.entity';

export function toUserProfileEntity(dto: UserProfile): UserProfileEntity {
  return {
    userId: dto.userId,
    email: dto.email,
    firstName: dto.firstName,
    lastName: dto.lastName,
    nickname: dto.nickname,
    fullName: dto.fullName,
    avatarUrl: dto.avatarUrl,
    emailVerified: dto.emailVerified,
  };
}

export function toPasskeyEntity(dto: PasskeyInfo): PasskeyEntity {
  return { id: dto.id, name: dto.name, backedUp: dto.backedUp, lastUsedAt: dto.lastUsedAt };
}

export function toSessionEntity(dto: SignedInDevice): SessionEntity {
  return {
    id: dto.id,
    userAgent: dto.userAgent,
    startedAt: dto.startedAt,
    lastActiveAt: dto.lastActiveAt,
    current: dto.current,
  };
}

export function toMfaStatusEntity(dto: MfaStatus): MfaStatusEntity {
  return { enabled: dto.enabled, recoveryCodesRemaining: dto.recoveryCodesRemaining };
}

export function toMfaSetupEntity(dto: MfaSetup): MfaSetupEntity {
  return { secret: dto.secret, otpauthUri: dto.otpauthUri };
}
