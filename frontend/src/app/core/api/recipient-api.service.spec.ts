import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RecipientInput } from '../models/wallet.models';
import { RecipientApiService } from './recipient-api.service';

describe('RecipientApiService', () => {
  let api: RecipientApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(RecipientApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('fetches the bank list once and shares it', () => {
    const received: unknown[] = [];
    api.banks().subscribe((banks) => received.push(banks));
    http.expectOne('/api/v1/banks').flush([]);
    api.banks().subscribe((banks) => received.push(banks));
    expect(received).toEqual([[], []]);
  });

  it('sends the bank code only for bank accounts and trims the value', () => {
    const bank: RecipientInput = { type: 'BANK_ACCOUNT', bankCode: 'KBANK', value: ' 123 ' };
    const phone: RecipientInput = { type: 'PROMPTPAY_PHONE', bankCode: 'KBANK', value: ' 081 ' };

    api.lookup(bank).subscribe();
    const lookup = http.expectOne('/api/v1/recipients/lookup');
    expect(lookup.request.body).toEqual({ type: 'BANK_ACCOUNT', bankCode: 'KBANK', value: '123' });
    lookup.flush({});

    api.save(phone, ' Mum ').subscribe();
    const save = http.expectOne('/api/v1/recipients/saved');
    expect(save.request.body).toEqual({
      recipient: { type: 'PROMPTPAY_PHONE', value: '081' },
      nickname: 'Mum',
    });
    save.flush({});

    api.linkAlias(phone).subscribe();
    const link = http.expectOne('/api/v1/me/aliases');
    expect(link.request.body).toEqual({ type: 'PROMPTPAY_PHONE', value: '081' });
    link.flush({});
  });

  it('searches saved recipients with an optional bank filter', () => {
    api.searchSaved('som', '').subscribe();
    http.expectOne('/api/v1/recipients/saved?q=som&limit=8').flush([]);
    api.searchSaved('som', 'SCB', 3).subscribe();
    const filtered = http.expectOne('/api/v1/recipients/saved?q=som&limit=3&bankCode=SCB');
    expect(filtered.request.method).toBe('GET');
    filtered.flush([]);
  });

  it('lists and deletes saved recipients and aliases', () => {
    api.listSaved().subscribe();
    http.expectOne('/api/v1/recipients/saved').flush([]);
    api.listAliases().subscribe();
    http.expectOne('/api/v1/me/aliases').flush([]);

    api.deleteSaved('a/b').subscribe();
    const saved = http.expectOne('/api/v1/recipients/saved/a%2Fb');
    expect(saved.request.method).toBe('DELETE');
    saved.flush(null);
    api.unlinkAlias('al-1').subscribe();
    const alias = http.expectOne('/api/v1/me/aliases/al-1');
    expect(alias.request.method).toBe('DELETE');
    alias.flush(null);
  });
});
