import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { SavedRecipient } from '../../core/models/wallet.models';
import { RecipientApiService } from '../../core/api/recipient-api.service';
import { RecipientAutocompleteComponent } from './recipient-autocomplete.component';

const entries = [
  {
    id: '1',
    nickname: 'Mom',
    type: 'PROMPTPAY_PHONE',
    bankCode: null,
    value: '0812345678',
    display: 'xxx-xxx-5678',
  },
  {
    id: '2',
    nickname: 'Max',
    type: 'PROMPTPAY_PHONE',
    bankCode: null,
    value: '0899999999',
    display: 'xxx-xxx-9999',
  },
] as SavedRecipient[];

describe('RecipientAutocompleteComponent', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('searches after typing pauses and picks an option with the keyboard', async () => {
    const searchSaved = vi.fn(() => of(entries));
    TestBed.configureTestingModule({
      imports: [RecipientAutocompleteComponent],
      providers: [{ provide: RecipientApiService, useValue: { searchSaved } }],
    });
    const fixture = TestBed.createComponent(RecipientAutocompleteComponent);
    const picked: SavedRecipient[] = [];
    fixture.componentInstance.selected.subscribe((s) => picked.push(s));
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const input = root.querySelector('input[role="combobox"]') as HTMLInputElement;

    input.value = 'm';
    input.dispatchEvent(new Event('input'));
    input.value = 'ma';
    input.dispatchEvent(new Event('input'));
    await vi.advanceTimersByTimeAsync(300);
    fixture.detectChanges();

    expect(searchSaved).toHaveBeenCalledTimes(1);
    expect(searchSaved).toHaveBeenCalledWith('ma', '');
    expect(input.getAttribute('aria-expanded')).toBe('true');
    expect(root.querySelectorAll('[role="option"]')).toHaveLength(2);

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    fixture.detectChanges();
    expect(input.getAttribute('aria-activedescendant')).toMatch(/-1$/);

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
    fixture.detectChanges();
    expect(picked.map((p) => p.nickname)).toEqual(['Max']);
    expect(input.getAttribute('aria-expanded')).toBe('false');
  });
});
