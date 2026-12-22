/**
 * Why a repository call failed (AIS `*FailedEntity`, one shape for every use case here).
 * Built by the data layer from the HTTP error; carries what the UI needs to react correctly.
 */
export class FailureEntity {
  /** HTTP status; 0 when the request never reached the server (offline, timeout). */
  readonly status: number;
  /** Business error code from the backend ProblemDetail, e.g. DAILY_LIMIT_EXCEEDED. */
  readonly code: string | null;
  /** User-facing message from the error catalog or the backend; null when none is known. */
  readonly message: string | null;
  /** The backend's raw `detail`, for screens that show it as is. */
  readonly detail: string | null;
  readonly requestId: string | null;
  readonly retryAfterSeconds: number | null;
  readonly fieldErrors: Readonly<Record<string, string>>;
  /**
   * The request may or may not have been applied (connection dropped, gateway timeout). Re-sending the same
   * idempotent request is the safe next step.
   */
  readonly outcomeUnknown: boolean;
  /** Already shown app-wide by the error layer (offline, 429, 5xx, forbidden): do not show it again. */
  readonly handledGlobally: boolean;

  constructor(init: {
    status: number;
    code?: string | null;
    message?: string | null;
    detail?: string | null;
    requestId?: string | null;
    retryAfterSeconds?: number | null;
    fieldErrors?: Record<string, string>;
    outcomeUnknown?: boolean;
    handledGlobally?: boolean;
  }) {
    this.status = init.status;
    this.code = init.code ?? null;
    this.message = init.message ?? null;
    this.detail = init.detail ?? null;
    this.requestId = init.requestId ?? null;
    this.retryAfterSeconds = init.retryAfterSeconds ?? null;
    this.fieldErrors = init.fieldErrors ?? {};
    this.outcomeUnknown = init.outcomeUnknown ?? false;
    this.handledGlobally = init.handledGlobally ?? false;
  }
}
