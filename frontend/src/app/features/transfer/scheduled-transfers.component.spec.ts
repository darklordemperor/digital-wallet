import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ScheduledTransfer } from '../../core/models/wallet.models';
import { RecipientApiService } from '../../core/api/recipient-api.service';
import { ScheduledTransferApiService } from '../../core/api/scheduled-transfer-api.service';
import { localInputToIso } from './domain/schedule-time';
import { ScheduledTransfersComponent } from './scheduled-transfers.component';

describe('ScheduledTransfersComponent', () => {
  const active: ScheduledTransfer = {
    id: 's-1',
    recipientEmail: null,
    recipientType: 'PROMPTPAY_PHONE',
    recipientBankCode: null,
    recipientDisplay: 'PromptPay 081-xxx-5678',
    amount: 500,
    note: 'Rent',
    frequency: 'MONTHLY',
    startAt: '2027-01-01T02:00:00Z',
    nextRunAt: '2027-01-01T02:00:00Z',
    status: 'ACTIVE',
    runCount: 0,
    lastRunAt: null,
    lastErrorCode: null,
    createdAt: '2026-12-18T00:00:00Z',
  };

  let api: Record<'list' | 'create' | 'pause' | 'resume' | 'cancel', ReturnType<typeof vi.fn>>;

  beforeEach(async () => {
    api = {
      list: vi.fn(() => of([active])),
      create: vi.fn(),
      pause: vi.fn(() => of({ ...active, status: 'PAUSED' })),
      resume: vi.fn(),
      cancel: vi.fn(),
    };
    await TestBed.configureTestingModule({
      imports: [ScheduledTransfersComponent],
      providers: [
        { provide: ScheduledTransferApiService, useValue: api },
        {
          provide: RecipientApiService,
          useValue: {
            banks: () =>
              of([
                {
                  code: '014',
                  shortName: 'SCB',
                  nameTh: 'ธนาคารไทยพาณิชย์',
                  nameEn: 'Siam Commercial Bank',
                  color: '#4E2A84',
                  accountLengths: [10],
                },
              ]),
          },
        },
      ],
    }).compileComponents();
  });

  function button(root: HTMLElement, label: string): HTMLButtonElement {
    const found = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === label,
    );
    if (!found) {
      throw new Error(`button "${label}" not found`);
    }
    return found;
  }

  function setValue(root: HTMLElement, selector: string, value: string): void {
    const el = root.querySelector<HTMLInputElement | HTMLSelectElement>(selector);
    if (!el) {
      throw new Error(`${selector} not found`);
    }
    el.value = value;
    el.dispatchEvent(new Event(el instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  it('lists schedules and pauses one in place', () => {
    const fixture = TestBed.createComponent(ScheduledTransfersComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.textContent).toContain('PromptPay 081-xxx-5678');

    button(root, 'Pause').click();
    fixture.detectChanges();

    expect(api['pause']).toHaveBeenCalledWith('s-1');
    expect(root.textContent).toContain('PAUSED');
    expect(button(root, 'Resume')).toBeTruthy();
  });

  it('creates a schedule with the start time converted to UTC', () => {
    api['create'].mockReturnValue(of({ ...active, id: 's-2', frequency: 'WEEKLY' }));
    const fixture = TestBed.createComponent(ScheduledTransfersComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'New schedule').click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('#sched-recipient-bank')!.click();
    fixture.detectChanges();
    root
      .querySelector<HTMLElement>('li[role="option"][aria-label="Siam Commercial Bank"]')!
      .click();
    fixture.detectChanges();
    setValue(root, '#sched-recipient-value', '2222222222');
    setValue(root, '#sched-amount', '250.5');
    setValue(root, '#sched-frequency', 'WEEKLY');
    setValue(root, '#sched-start', '2027-03-01T09:30');
    fixture.detectChanges();

    button(root, 'Create schedule').click();
    fixture.detectChanges();

    expect(api['create']).toHaveBeenCalledWith({
      recipient: { type: 'BANK_ACCOUNT', bankCode: '014', value: '2222222222' },
      amount: 250.5,
      note: '',
      frequency: 'WEEKLY',
      startAt: localInputToIso('2027-03-01T09:30'),
    });
    expect(root.querySelector('form')).toBeNull();
  });

  it('shows the server problem detail when creation is rejected', () => {
    api['create'].mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 422,
            error: {
              code: 'SELF_TRANSFER_NOT_ALLOWED',
              detail: 'You cannot transfer to yourself.',
            },
          }),
      ),
    );
    const fixture = TestBed.createComponent(ScheduledTransfersComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'New schedule').click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('#sched-recipient-bank')!.click();
    fixture.detectChanges();
    root
      .querySelector<HTMLElement>('li[role="option"][aria-label="Siam Commercial Bank"]')!
      .click();
    fixture.detectChanges();
    setValue(root, '#sched-recipient-value', '2222222222');
    setValue(root, '#sched-amount', '10');
    fixture.detectChanges();
    button(root, 'Create schedule').click();
    fixture.detectChanges();

    expect(root.textContent).toContain('You cannot transfer to yourself.');
  });

  it('converts datetime-local input to an ISO instant', () => {
    expect(localInputToIso('2027-03-01T09:30')).toBe(new Date('2027-03-01T09:30').toISOString());
  });
});
