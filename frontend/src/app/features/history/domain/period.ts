/** Quick period pills of the history filter ('' = all time, 'custom' = dates picked by hand). */
export type PeriodPreset = '' | 'today' | '7d' | '30d' | 'month' | 'custom';

/**
 * Start of a quick period in local time, ending at `now`: today 00:00, 7 or 30 days back at 00:00, or the
 * first day of this month. Null for "all time" and "custom", which have no computed start.
 */
export function periodStart(preset: PeriodPreset, now: Date): Date | null {
  const start = new Date(now);
  switch (preset) {
    case 'today':
      break;
    case '7d':
      start.setDate(start.getDate() - 7);
      break;
    case '30d':
      start.setDate(start.getDate() - 30);
      break;
    case 'month':
      start.setDate(1);
      break;
    default:
      return null;
  }
  start.setHours(0, 0, 0, 0);
  return start;
}
