import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { LiveNotification } from '../../core/models/wallet.models';
import { NotificationApiService } from '../../core/services/notification-api.service';
import { NotificationStreamService } from '../../core/services/notification-stream.service';
import { NotificationBellComponent } from './notification-bell.component';

describe('NotificationBellComponent', () => {
  const latest = signal<LiveNotification | null>(null);
  let api: Record<'list' | 'unreadCount' | 'markRead' | 'markAllRead', ReturnType<typeof vi.fn>>;

  beforeEach(async () => {
    latest.set(null);
    api = {
      list: vi.fn(() =>
        of([
          {
            id: 'n-1',
            type: 'TRANSFER_RECEIVED',
            title: 'Money received',
            body: 'Alice Anders sent you 120.00 THB.',
            referenceId: 't-1',
            read: false,
            createdAt: '2026-12-18T01:00:00Z',
          },
        ]),
      ),
      unreadCount: vi.fn(() => of({ unread: 1 })),
      markRead: vi.fn(() => of(undefined)),
      markAllRead: vi.fn(() => of({ updated: 1 })),
    };
    await TestBed.configureTestingModule({
      imports: [NotificationBellComponent],
      providers: [
        { provide: NotificationApiService, useValue: api },
        { provide: NotificationStreamService, useValue: { latestNotification: latest } },
      ],
    }).compileComponents();
  });

  it('shows the unread badge, opens the inbox and marks an item read', () => {
    const fixture = TestBed.createComponent(NotificationBellComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('[data-testid="unread-badge"]')?.textContent?.trim()).toBe('1');

    root.querySelector<HTMLButtonElement>('button[aria-expanded]')!.click();
    fixture.detectChanges();
    expect(root.textContent).toContain('Alice Anders sent you 120.00 THB.');

    Array.from(root.querySelectorAll('li button'))[0].dispatchEvent(new Event('click'));
    fixture.detectChanges();

    expect(api['markRead']).toHaveBeenCalledWith('n-1');
    expect(root.querySelector('[data-testid="unread-badge"]')).toBeNull();
  });

  it('refreshes the unread count when a live notification arrives', () => {
    const fixture = TestBed.createComponent(NotificationBellComponent);
    fixture.detectChanges();
    expect(api['unreadCount']).toHaveBeenCalledTimes(1);

    api['unreadCount'].mockReturnValue(of({ unread: 2 }));
    latest.set({
      id: 'n-2',
      type: 'TRANSFER_RECEIVED',
      title: 'Money received',
      body: 'Bob sent you 5.00 THB.',
      amount: 5,
      currency: 'THB',
      createdAt: '2026-12-18T02:00:00Z',
    });
    fixture.detectChanges();

    expect(api['unreadCount']).toHaveBeenCalledTimes(2);
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('[data-testid="unread-badge"]')
        ?.textContent,
    ).toContain('2');
  });
});
