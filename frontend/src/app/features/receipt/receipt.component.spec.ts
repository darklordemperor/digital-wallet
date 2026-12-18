import { ComponentRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { TransferReceipt } from '../../core/models/wallet.models';
import { RecipientApiService } from '../../core/services/recipient-api.service';
import { WalletApiService } from '../../core/services/wallet-api.service';
import { ReceiptComponent } from './receipt.component';
import { ReceiptImageService } from './receipt-image';

describe('ReceiptComponent', () => {
  const receipt: TransferReceipt = {
    transferId: 'tx-1',
    reference: 'ABCDEF012345',
    status: 'COMPLETED',
    viewerRole: 'SENDER',
    amount: 250.5,
    fee: 0,
    note: 'Lunch',
    createdAt: '2026-12-19T02:00:00Z',
    senderName: 'Alice S***',
    recipientName: 'Bob N***',
    recipientDisplay: 'SCB xxx-x-x2222-x',
    recipientType: 'BANK_ACCOUNT',
    recipientBankCode: '014',
    balanceAfter: 749.5,
  };
  let api: { getReceipt: ReturnType<typeof vi.fn>; addFavorite: ReturnType<typeof vi.fn> };

  beforeEach(async () => {
    api = {
      getReceipt: vi.fn(() => of(receipt)),
      addFavorite: vi.fn(() => of({ id: 'f-1' })),
    };
    await TestBed.configureTestingModule({
      imports: [ReceiptComponent],
      providers: [
        provideRouter([]),
        { provide: WalletApiService, useValue: api },
        { provide: RecipientApiService, useValue: { banks: () => of([]) } },
      ],
    }).compileComponents();
  });

  function create(): { root: HTMLElement; detect: () => void } {
    const fixture = TestBed.createComponent(ReceiptComponent);
    (fixture.componentRef as ComponentRef<ReceiptComponent>).setInput('id', 'tx-1');
    fixture.detectChanges();
    return { root: fixture.nativeElement as HTMLElement, detect: () => fixture.detectChanges() };
  }

  function button(root: HTMLElement, text: string): HTMLButtonElement {
    return Array.from(root.querySelectorAll('button')).find((b) => b.textContent?.includes(text))!;
  }

  it('shows the transfer details with masked parties', () => {
    const { root } = create();
    expect(api.getReceipt).toHaveBeenCalledWith('tx-1');
    expect(root.querySelector('[data-testid="receipt-amount"]')?.textContent?.trim()).toBe(
      '250.50 THB',
    );
    expect(root.querySelector('[data-testid="receipt-ref"]')?.textContent).toBe('ABCDEF012345');
    expect(root.textContent).toContain('SCB xxx-x-x2222-x');
    expect(root.textContent).toContain('749.50 THB');
    expect(root.querySelector('img')?.getAttribute('src')).toBe('/banks/014.png');
  });

  it('adds the transfer to favorites with a nickname', () => {
    const { root, detect } = create();
    button(root, 'Add to favorites').click();
    detect();
    const input = root.querySelector<HTMLInputElement>('#favorite-nickname')!;
    input.value = 'Bob lunch';
    input.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    detect();

    expect(api.addFavorite).toHaveBeenCalledWith('tx-1', 'Bob lunch');
    expect(root.textContent).toContain('★ In favorites');
  });

  it('renders the receipt to a PNG download', async () => {
    const canvas = document.createElement('canvas');
    const images = TestBed.inject(ReceiptImageService);
    const draw = vi.spyOn(images, 'draw').mockReturnValue(canvas);
    const download = vi.spyOn(images, 'download').mockResolvedValue(undefined);
    vi.spyOn(images, 'loadIcon').mockResolvedValue(null);
    const { root } = create();

    button(root, 'Save as image').click();
    await vi.waitFor(() => expect(download).toHaveBeenCalled());

    expect(draw.mock.calls[0][0].receipt.reference).toBe('ABCDEF012345');
    expect(download).toHaveBeenCalledWith(canvas, 'receipt-ABCDEF012345.png');
  });
});
