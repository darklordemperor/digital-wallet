const pad = (n: number) => String(n).padStart(2, '0');

/** Converts a value from <input type="datetime-local"> (local time, no zone) to a UTC ISO instant. */
export function localInputToIso(value: string): string {
  return new Date(value).toISOString();
}

/** The next full hour after `now`, formatted for datetime-local (yyyy-MM-ddTHH:mm in local time). */
export function defaultStartLocal(now: Date = new Date()): string {
  const d = new Date(now);
  d.setMinutes(0, 0, 0);
  d.setHours(d.getHours() + 1);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
