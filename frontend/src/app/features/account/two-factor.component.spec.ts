import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AccountApiService } from '../../core/services/account-api.service';
import { TwoFactorComponent } from './two-factor.component';

describe('TwoFactorComponent', () => {
  let api: Record<'mfaStatus' | 'mfaSetup' | 'mfaEnable' | 'mfaDisable', ReturnType<typeof vi.fn>>;

  beforeEach(async () => {
    api = {
      mfaStatus: vi.fn(() => of({ enabled: false, recoveryCodesRemaining: 0 })),
      mfaSetup: vi.fn(() =>
        of({
          secret: 'JBSWY3DPEHPK3PXP',
          otpauthUri: 'otpauth://totp/Digital%20Wallet:a%40example.com?secret=JBSWY3DPEHPK3PXP',
        }),
      ),
      mfaEnable: vi.fn(() => of({ recoveryCodes: ['AAAAA-BBBBB', 'CCCCC-DDDDD'] })),
      mfaDisable: vi.fn(() => of(undefined)),
    };
    await TestBed.configureTestingModule({
      imports: [TwoFactorComponent],
      providers: [{ provide: AccountApiService, useValue: api }],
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

  function type(root: HTMLElement, selector: string, value: string): void {
    const input = root.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  it('sets up 2FA and shows the recovery codes once', () => {
    const fixture = TestBed.createComponent(TwoFactorComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('[data-testid="mfa-status"]')?.textContent?.trim()).toBe('Off');

    button(root, 'Set up two-factor').click();
    fixture.detectChanges();
    expect(root.querySelector('[data-testid="mfa-secret"]')?.textContent).toBe('JBSWY3DPEHPK3PXP');

    type(root, '#mfa-enable-code', '123456');
    button(root, 'Turn on').click();
    fixture.detectChanges();

    expect(api['mfaEnable']).toHaveBeenCalledWith('123456');
    expect(root.querySelector('[data-testid="recovery-codes"]')?.textContent).toContain(
      'AAAAA-BBBBB',
    );

    api['mfaStatus'].mockReturnValue(of({ enabled: true, recoveryCodesRemaining: 2 }));
    button(root, 'I saved them').click();
    fixture.detectChanges();
    expect(root.querySelector('[data-testid="recovery-codes"]')).toBeNull();
    expect(root.textContent).toContain('2 recovery codes left.');
  });

  it('shows the server message for a wrong code', () => {
    api['mfaEnable'].mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 403,
            error: { code: 'MFA_INVALID', detail: 'The code is not valid.' },
          }),
      ),
    );
    const fixture = TestBed.createComponent(TwoFactorComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Set up two-factor').click();
    fixture.detectChanges();
    type(root, '#mfa-enable-code', '000000');
    button(root, 'Turn on').click();
    fixture.detectChanges();

    expect(root.textContent).toContain('The code is not valid.');
  });

  it('turns 2FA off with password and code', () => {
    api['mfaStatus'].mockReturnValue(of({ enabled: true, recoveryCodesRemaining: 10 }));
    const fixture = TestBed.createComponent(TwoFactorComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Turn off two-factor').click();
    fixture.detectChanges();
    type(root, '#mfa-disable-password', 'StrongPassword123!');
    type(root, '#mfa-disable-code', '654321');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    expect(api['mfaDisable']).toHaveBeenCalledWith('StrongPassword123!', '654321');
  });
});
