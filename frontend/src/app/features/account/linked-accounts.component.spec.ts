import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { RecipientApiService } from '../../core/services/recipient-api.service';
import { LinkedAccountsComponent } from './linked-accounts.component';

describe('LinkedAccountsComponent', () => {
  let api: Record<'banks' | 'listAliases' | 'linkAlias' | 'unlinkAlias', ReturnType<typeof vi.fn>>;

  beforeEach(async () => {
    api = {
      banks: vi.fn(() =>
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
      ),
      listAliases: vi.fn(() =>
        of([
          {
            id: 'a-1',
            type: 'PROMPTPAY_PHONE',
            bankCode: null,
            value: '0812345678',
            display: 'PromptPay 081-xxx-5678',
            createdAt: '2026-12-18T00:00:00Z',
          },
        ]),
      ),
      linkAlias: vi.fn(),
      unlinkAlias: vi.fn(() => of(undefined)),
    };
    await TestBed.configureTestingModule({
      imports: [LinkedAccountsComponent],
      providers: [{ provide: RecipientApiService, useValue: api }],
    }).compileComponents();
  });

  function typeValue(root: HTMLElement, value: string): void {
    const input = root.querySelector<HTMLInputElement>('#alias-value')!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  it('links a bank account picked from the bank grid', () => {
    api['linkAlias'].mockReturnValue(
      of({
        id: 'a-2',
        type: 'BANK_ACCOUNT',
        bankCode: '014',
        value: '1234567890',
        display: 'SCB xxx-x-x6789-x',
        createdAt: '2026-12-18T00:00:00Z',
      }),
    );
    const fixture = TestBed.createComponent(LinkedAccountsComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.textContent).toContain('PromptPay 081-xxx-5678');

    root.querySelector<HTMLButtonElement>('button[aria-haspopup="listbox"]')!.click();
    fixture.detectChanges();
    root
      .querySelector<HTMLElement>('li[role="option"][aria-label="Siam Commercial Bank"]')!
      .click();
    typeValue(root, '123-4-56789-0');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(api['linkAlias']).toHaveBeenCalledWith({
      type: 'BANK_ACCOUNT',
      bankCode: '014',
      value: '1234567890',
    });
    expect(root.textContent).toContain('SCB xxx-x-x6789-x');
  });

  it('shows the conflict message when the number belongs to someone else', () => {
    api['linkAlias'].mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { detail: 'This phone number or account is already linked to a wallet.' },
          }),
      ),
    );
    const fixture = TestBed.createComponent(LinkedAccountsComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    root.querySelector<HTMLButtonElement>('#alias-bank')!.click();
    fixture.detectChanges();
    root
      .querySelector<HTMLElement>('li[role="option"][aria-label="Siam Commercial Bank"]')!
      .click();
    fixture.detectChanges();
    typeValue(root, '1234567890');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(root.textContent).toContain('already linked');
  });

  it('unlinks an alias', () => {
    const fixture = TestBed.createComponent(LinkedAccountsComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    root
      .querySelector<HTMLButtonElement>('button[aria-label="Unlink PromptPay 081-xxx-5678"]')!
      .click();
    fixture.detectChanges();

    expect(api['unlinkAlias']).toHaveBeenCalledWith('a-1');
    expect(root.textContent).toContain('Nothing linked yet.');
  });
});
