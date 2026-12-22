/** An entry of the notification inbox (bell). */
export interface NotificationEntity {
  readonly id: string;
  readonly type: string;
  readonly title: string;
  readonly body: string;
  readonly referenceId: string | null;
  readonly read: boolean;
  readonly createdAt: string;
}
