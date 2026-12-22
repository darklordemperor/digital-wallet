import { WalletStatus } from '../../../domain/entities/wallet/wallet.entity';

/** Freeze an active wallet, unfreeze a frozen one. */
export function toggledWalletStatus(status: WalletStatus): WalletStatus {
  return status === 'FROZEN' ? 'ACTIVE' : 'FROZEN';
}

export type DailyLimitInput = { ok: true; limit: number | null } | { ok: false; error: string };

/**
 * Reads the admin's daily-limit field: empty means "back to the default limit" (null), otherwise a
 * positive amount. The backend validates again; this only gives a quick message.
 */
export function parseDailyLimit(raw: number | string | null): DailyLimitInput {
  if (raw === null || raw === '') {
    return { ok: true, limit: null };
  }
  const limit = Number(raw);
  if (!Number.isFinite(limit) || limit <= 0) {
    return { ok: false, error: 'Enter a positive amount or leave it empty.' };
  }
  return { ok: true, limit };
}

/** The month before `now` as yyyy-MM (local time), the default for a statement job run. */
export function previousMonth(now: Date): string {
  const d = new Date(now.getFullYear(), now.getMonth() - 1, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
}
