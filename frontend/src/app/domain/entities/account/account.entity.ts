export interface UserProfileEntity {
  readonly userId: string;
  readonly email: string;
  readonly firstName: string;
  readonly lastName: string | null;
  readonly nickname: string | null;
  readonly fullName: string;
  /** Data URL of the 256x256 avatar, or null. */
  readonly avatarUrl: string | null;
  readonly emailVerified: boolean;
}

export interface UpdateProfileRequest {
  readonly firstName: string;
  readonly lastName: string | null;
  readonly nickname: string | null;
  readonly avatarUrl: string | null;
}

/** One sign-in on one device. */
export interface SessionEntity {
  readonly id: string;
  readonly userAgent: string | null;
  readonly startedAt: string;
  readonly lastActiveAt: string;
  /** The device this page runs on. */
  readonly current: boolean;
}

export interface PasskeyEntity {
  readonly id: string;
  readonly name: string;
  /** Synchronized between the devices of the user. Otherwise it is lost together with the device. */
  readonly backedUp: boolean;
  readonly lastUsedAt: string | null;
}

export interface MfaStatusEntity {
  readonly enabled: boolean;
  readonly recoveryCodesRemaining: number;
}

/** Secret to scan into an authenticator app (shown once, before 2FA is enabled). */
export interface MfaSetupEntity {
  readonly secret: string;
  readonly otpauthUri: string;
}
