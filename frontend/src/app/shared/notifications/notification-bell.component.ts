import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { NotificationEntity } from '../../domain/entities/notification/notification.entity';
import { NotificationsFacade } from './data-access/notifications.facade';
import { NotificationStreamService } from '../../core/notifications/notification-stream.service';

/** Bell with unread badge and a dropdown inbox. Refreshes whenever a live notification arrives. */
@Component({
  selector: 'app-notification-bell',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="relative">
      <button
        type="button"
        (click)="toggle()"
        [attr.aria-expanded]="open()"
        [attr.aria-label]="
          unread() > 0 ? 'Notifications, ' + unread() + ' unread' : 'Notifications'
        "
        class="relative h-9 w-9 rounded-lg bg-slate-100 hover:bg-slate-200 flex items-center justify-center cursor-pointer"
      >
        <svg viewBox="0 0 24 24" class="h-5 w-5 text-slate-700" aria-hidden="true">
          <path
            fill="currentColor"
            d="M12 22a2.5 2.5 0 0 0 2.45-2h-4.9A2.5 2.5 0 0 0 12 22Zm7-6V11a7 7 0 0 0-5.5-6.84V3.5a1.5 1.5 0 0 0-3 0v.66A7 7 0 0 0 5 11v5l-2 2v1h18v-1l-2-2Z"
          />
        </svg>
        @if (unread() > 0) {
          <span
            data-testid="unread-badge"
            class="absolute -top-1 -right-1 min-w-5 h-5 px-1 rounded-full bg-rose-600 text-white text-[11px] font-bold flex items-center justify-center"
            >{{ unread() > 99 ? '99+' : unread() }}</span
          >
        }
      </button>

      @if (open()) {
        <div
          role="dialog"
          aria-label="Notifications"
          i18n-aria-label="@@notification-bell.notifications"
          [class]="
            'absolute z-40 w-80 max-w-[calc(100vw-2rem)] bg-white border border-slate-200 rounded-2xl shadow-lg ' +
            (align() === 'left' ? 'left-0 bottom-full mb-2' : 'right-0 mt-2')
          "
        >
          <div class="flex items-center justify-between px-4 py-3 border-b border-slate-100">
            <p
              class="text-sm font-semibold text-slate-900"
              i18n="@@notification-bell.notifications"
            >
              Notifications
            </p>
            @if (unread() > 0) {
              <button
                type="button"
                (click)="markAllRead()"
                class="text-xs font-medium text-blue-700 hover:underline cursor-pointer"
                i18n="@@notification-bell.mark-all-as-read"
              >
                Mark all as read
              </button>
            }
          </div>
          @if (items().length === 0) {
            <p
              class="px-4 py-6 text-sm text-slate-500 text-center"
              i18n="@@notification-bell.no-notifications-yet"
            >
              No notifications yet.
            </p>
          } @else {
            <ul class="max-h-96 overflow-y-auto divide-y divide-slate-100">
              @for (n of items(); track n.id) {
                <li>
                  <button
                    type="button"
                    (click)="markRead(n)"
                    [class]="
                      'w-full text-left px-4 py-3 hover:bg-slate-50 cursor-pointer ' +
                      (n.read ? '' : 'bg-sky-50/60')
                    "
                  >
                    <p class="text-sm text-slate-900 flex items-center gap-2">
                      @if (!n.read) {
                        <span
                          class="h-2 w-2 rounded-full bg-blue-600"
                          aria-label="Unread"
                          i18n-aria-label="@@notification-bell.unread"
                        ></span>
                      }
                      <span class="font-semibold">{{ n.title }}</span>
                    </p>
                    <p class="text-sm text-slate-600">{{ n.body }}</p>
                    <p class="text-xs text-slate-400 mt-0.5">{{ n.createdAt | date: 'medium' }}</p>
                  </button>
                </li>
              }
            </ul>
          }
        </div>
      }
    </div>
  `,
})
export class NotificationBellComponent implements OnInit {
  private readonly data = inject(NotificationsFacade);
  private readonly stream = inject(NotificationStreamService);

  /** 'left' opens up and to the right (sidebar footer); 'right' opens down and to the left (header). */
  readonly align = input<'left' | 'right'>('right');

  protected readonly open = signal(false);
  protected readonly unread = signal(0);
  protected readonly items = signal<readonly NotificationEntity[]>([]);

  constructor() {
    effect(() => {
      // A live "money received" event means the inbox changed.
      if (this.stream.latestNotification()) {
        this.refresh();
      }
    });
  }

  ngOnInit(): void {
    this.refresh();
  }

  protected toggle(): void {
    this.open.update((v) => !v);
    if (this.open()) {
      this.loadItems();
    }
  }

  protected markRead(n: NotificationEntity): void {
    if (n.read) {
      return;
    }
    this.data.markRead(n.id).subscribe({
      next: () => {
        this.items.update((list) => list.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
        this.unread.update((c) => Math.max(0, c - 1));
      },
    });
  }

  protected markAllRead(): void {
    this.data.markAllRead().subscribe({
      next: () => {
        this.items.update((list) => list.map((x) => ({ ...x, read: true })));
        this.unread.set(0);
      },
    });
  }

  private refresh(): void {
    this.data.unreadCount().subscribe({ next: (res) => this.unread.set(res.unread) });
    if (this.open()) {
      this.loadItems();
    }
  }

  private loadItems(): void {
    this.data.list(20).subscribe({ next: (list) => this.items.set(list) });
  }
}
