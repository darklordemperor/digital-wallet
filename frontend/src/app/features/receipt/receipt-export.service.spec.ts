import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { BROWSER_WINDOW } from '../../core/permissions/browser-window';
import { ReceiptExportService } from './receipt-export.service';

const png = new Blob(['png'], { type: 'image/png' });

function domError(name: string): Error {
  return Object.assign(new Error(name), { name });
}

function setup(win: object) {
  TestBed.configureTestingModule({ providers: [{ provide: BROWSER_WINDOW, useValue: win }] });
  return TestBed.inject(ReceiptExportService);
}

describe('ReceiptExportService', () => {
  it('writes the PNG through the save picker and closes the stream', async () => {
    const writable = { write: vi.fn(async () => undefined), close: vi.fn(async () => undefined) };
    const showSaveFilePicker = vi.fn(async () => ({ createWritable: async () => writable }));
    const service = setup({ navigator: {}, showSaveFilePicker });

    expect(await service.saveAs(png, 'receipt-1.png')).toBe('done');
    expect(showSaveFilePicker).toHaveBeenCalledWith(
      expect.objectContaining({ suggestedName: 'receipt-1.png' }),
    );
    expect(writable.write).toHaveBeenCalledWith(png);
    expect(writable.close).toHaveBeenCalled();
  });

  it('separates cancel, denied, unsupported and failure', async () => {
    const reject = (name: string) =>
      setup({ navigator: {}, showSaveFilePicker: () => Promise.reject(domError(name)) });
    expect(await reject('AbortError').saveAs(png, 'r.png')).toBe('cancelled');
    TestBed.resetTestingModule();
    expect(await reject('NotAllowedError').saveAs(png, 'r.png')).toBe('denied');
    TestBed.resetTestingModule();
    expect(await reject('TypeError').saveAs(png, 'r.png')).toBe('failed');
    TestBed.resetTestingModule();
    expect(await setup({ navigator: {} }).saveAs(png, 'r.png')).toBe('unsupported');
  });

  it('shares the file only when the browser can share files', async () => {
    const share = vi.fn(async () => undefined);
    const service = setup({ navigator: { share, canShare: () => true } });

    expect(service.canShare(png, 'r.png')).toBe(true);
    expect(await service.share(png, 'r.png', 'Receipt')).toBe('done');
    const shared = share.mock.calls[0] as unknown as [{ files: File[]; title: string }];
    expect(shared[0].files[0].name).toBe('r.png');
    expect(shared[0].files[0].type).toBe('image/png');

    TestBed.resetTestingModule();
    const noFiles = setup({ navigator: { share, canShare: () => false } });
    expect(await noFiles.share(png, 'r.png', 'Receipt')).toBe('unsupported');

    TestBed.resetTestingModule();
    const cancelled = setup({
      navigator: { share: () => Promise.reject(domError('AbortError')), canShare: () => true },
    });
    expect(await cancelled.share(png, 'r.png', 'Receipt')).toBe('cancelled');
  });
});
