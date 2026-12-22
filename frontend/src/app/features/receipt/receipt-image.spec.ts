import { vi } from 'vitest';
import { TransferReceiptEntity } from '../../domain/entities/transfer/transfer.entity';
import { ReceiptImageInput, ReceiptImageService, drawReceipt } from './receipt-image';

const receipt: TransferReceiptEntity = {
  transferId: 't-1',
  reference: 'REF-001',
  status: 'COMPLETED',
  viewerRole: 'SENDER',
  amount: 1250.5,
  fee: 0,
  note: 'Lunch',
  createdAt: '2026-12-01T05:00:00Z',
  senderName: 'Alice',
  recipientName: 'Bob',
  recipientDisplay: 'xxx-x-x1234-x',
  recipientType: 'BANK_ACCOUNT',
  recipientBankCode: 'KBANK',
  balanceAfter: 98.25,
};

/** jsdom has no canvas: records the drawn text and reports 8 px per character. */
function fakeContext() {
  const texts: string[] = [];
  const drawImage = vi.fn();
  const ctx = new Proxy({} as Record<string, unknown>, {
    get(target, name: string) {
      if (name === 'fillText') return (text: string) => texts.push(text);
      if (name === 'measureText') return (text: string) => ({ width: text.length * 8 });
      if (name === 'createLinearGradient') return () => ({ addColorStop: vi.fn() });
      if (name === 'drawImage') return drawImage;
      return target[name] ?? vi.fn();
    },
  });
  vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as never);
  return { texts, drawImage };
}

function input(changes: Partial<TransferReceiptEntity> = {}, icon: unknown = null) {
  return {
    receipt: { ...receipt, ...changes },
    channelLabel: 'KBank',
    dateText: '1 Dec 2026, 12:00',
    icon,
  } as ReceiptImageInput;
}

describe('drawReceipt', () => {
  afterEach(() => vi.restoreAllMocks());

  it('draws the amount, parties, reference, note and balance', () => {
    const { texts } = fakeContext();
    const canvas = drawReceipt(input());
    expect(canvas.width).toBe(840);
    expect(texts).toEqual(
      expect.arrayContaining([
        'Transfer successful',
        '1,250.50 THB',
        'Alice',
        'Bob · KBank',
        'REF-001',
        'Lunch',
        '98.25 THB',
      ]),
    );
  });

  it('leaves the balance and note out of the recipient copy of a reversed transfer', () => {
    const { texts } = fakeContext();
    const full = drawReceipt(input()).height;
    texts.length = 0;
    const canvas = drawReceipt(input({ status: 'REVERSED', note: null, balanceAfter: null }));
    expect(texts).toContain('Transfer reversed');
    expect(texts).not.toContain('Balance after');
    expect(texts).not.toContain('Note');
    expect(canvas.height).toBe(full - 2 * 34 * 2);
  });

  it('shortens values that do not fit the row', () => {
    const { texts } = fakeContext();
    drawReceipt(input({ note: 'x'.repeat(80) }));
    expect(texts).toContain('x'.repeat(29) + '…');
  });

  it('draws the icon only once it has loaded', () => {
    const { drawImage } = fakeContext();
    drawReceipt(input({}, { complete: true, naturalWidth: 0 }));
    expect(drawImage).not.toHaveBeenCalled();
    drawReceipt(input({}, { complete: true, naturalWidth: 24 }));
    expect(drawImage).toHaveBeenCalledOnce();
  });
});

describe('ReceiptImageService', () => {
  const service = new ReceiptImageService();
  const png = new Blob(['png'], { type: 'image/png' });
  const canvasWith = (blob: Blob | null) =>
    ({ toBlob: (done: BlobCallback) => done(blob) }) as HTMLCanvasElement;

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    vi.useRealTimers();
  });

  it('downloads the PNG under the given name and frees the object URL', async () => {
    vi.useFakeTimers();
    const revokeObjectURL = vi.fn();
    vi.stubGlobal('URL', { createObjectURL: () => 'blob:receipt', revokeObjectURL });
    const clicked: string[] = [];
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      clicked.push(this.download);
    });

    await service.download(canvasWith(png), 'receipt-1.png');
    expect(clicked).toEqual(['receipt-1.png']);
    vi.advanceTimersByTime(1000);
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:receipt');
  });

  it('returns the PNG bytes and rejects when the browser produces none', async () => {
    expect(await service.toPng(canvasWith(png))).toBe(png);
    await expect(service.toPng(canvasWith(null))).rejects.toThrow('Could not create the image.');
    await expect(service.download(canvasWith(null), 'r.png')).rejects.toThrow(
      'Could not create the image.',
    );
  });

  it('resolves the icon on load, and null on error or after two seconds', async () => {
    vi.useFakeTimers();
    const images: { onload?: () => void; onerror?: () => void }[] = [];
    vi.stubGlobal(
      'Image',
      class {
        constructor() {
          images.push(this);
        }
      },
    );

    const loaded = service.loadIcon('a.svg');
    images[0].onload?.();
    expect(await loaded).toBe(images[0]);

    const failed = service.loadIcon('b.svg');
    images[1].onerror?.();
    expect(await failed).toBeNull();

    const slow = service.loadIcon('c.svg');
    vi.advanceTimersByTime(2000);
    expect(await slow).toBeNull();
  });
});
