/** A simulated outgoing email (nothing is really sent), e.g. an OTP or 3-D Secure code. */
export interface MockEmailEntity {
  readonly id: string;
  readonly to: string;
  readonly subject: string;
  readonly body: string;
  readonly sentAt: string;
}
