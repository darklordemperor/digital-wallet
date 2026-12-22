import { Injectable } from '@angular/core';
import { TransferReceiptEntity } from '../../domain/entities/transfer/transfer.entity';
import { formatThb } from '../../shared/money/thb-format';

const WIDTH = 420;
const FONT = '"Segoe UI", "Noto Sans Thai", "Leelawadee UI", Tahoma, sans-serif';

export interface ReceiptImageInput {
  receipt: TransferReceiptEntity;
  /** Bank short name or "PromptPay" shown next to the masked number. */
  channelLabel: string;
  /** Date already formatted for display in the user's locale/time zone. */
  dateText: string;
  /** Recipient icon (same-origin SVG/PNG); drawn when loaded, skipped otherwise. */
  icon: HTMLImageElement | null;
}

/**
 * Draws the receipt onto a canvas (2x for sharp output) and returns it. Drawn by hand rather than
 * screenshotting the DOM, so the image does not depend on CSS features or fonts a DOM-to-image
 * library might not reproduce.
 */
export function drawReceipt(input: ReceiptImageInput, scale = 2): HTMLCanvasElement {
  const { receipt } = input;
  const rows: [string, string][] = [
    [$localize`:@@receipt.from:From`, receipt.senderName],
    [$localize`:@@receipt.png.to:To`, receipt.recipientName],
    [$localize`:@@receipt.png.account:Account`, receipt.recipientDisplay],
    [$localize`:@@receipt.date:Date`, input.dateText],
    [$localize`:@@receipt.reference:Reference`, receipt.reference],
    [$localize`:@@receipt.fee:Fee`, `${money(receipt.fee)} THB`],
  ];
  if (receipt.note) {
    rows.push([$localize`:@@receipt.note:Note`, receipt.note]);
  }
  if (receipt.balanceAfter !== null) {
    rows.push([
      $localize`:@@receipt.balanceAfter:Balance after`,
      `${money(receipt.balanceAfter)} THB`,
    ]);
  }

  const height = 300 + rows.length * 34 + 70;
  const canvas = document.createElement('canvas');
  canvas.width = WIDTH * scale;
  canvas.height = height * scale;
  const ctx = canvas.getContext('2d');
  if (!ctx) {
    return canvas;
  }
  ctx.scale(scale, scale);

  // Card background and brand header.
  ctx.fillStyle = '#F1F5F9';
  ctx.fillRect(0, 0, WIDTH, height);
  roundRect(ctx, 16, 16, WIDTH - 32, height - 32, 18, '#FFFFFF');
  const header = ctx.createLinearGradient(16, 16, WIDTH - 16, 16);
  header.addColorStop(0, '#0B3B8C');
  header.addColorStop(1, '#1BA5E1');
  roundRect(ctx, 16, 16, WIDTH - 32, 64, 18, header, true);
  ctx.fillStyle = '#FFFFFF';
  ctx.font = `700 18px ${FONT}`;
  ctx.textBaseline = 'middle';
  ctx.fillText('Digital Wallet', 36, 48);
  ctx.font = `500 12px ${FONT}`;
  ctx.textAlign = 'right';
  ctx.fillText($localize`:@@receipt.transfer-receipt:Transfer receipt`, WIDTH - 36, 48);
  ctx.textAlign = 'left';

  // Status badge.
  const reversed = receipt.status === 'REVERSED';
  ctx.beginPath();
  ctx.arc(WIDTH / 2, 122, 22, 0, Math.PI * 2);
  ctx.fillStyle = reversed ? '#FEF3C7' : '#D1FAE5';
  ctx.fill();
  ctx.fillStyle = reversed ? '#B45309' : '#047857';
  ctx.font = `700 22px ${FONT}`;
  ctx.textAlign = 'center';
  ctx.fillText(reversed ? '↺' : '✓', WIDTH / 2, 123);
  ctx.font = `600 15px ${FONT}`;
  ctx.fillText(
    reversed
      ? $localize`:@@receipt.reversed:Transfer reversed`
      : $localize`:@@receipt.success:Transfer successful`,
    WIDTH / 2,
    164,
  );

  // Amount.
  ctx.fillStyle = '#0F172A';
  ctx.font = `700 30px ${FONT}`;
  ctx.fillText(`${money(receipt.amount)} THB`, WIDTH / 2, 204);
  ctx.textAlign = 'left';

  // Recipient line with icon.
  const iconY = 232;
  if (input.icon && input.icon.complete && input.icon.naturalWidth > 0) {
    ctx.drawImage(input.icon, 36, iconY, 24, 24);
  }
  ctx.fillStyle = '#334155';
  ctx.font = `600 13px ${FONT}`;
  ctx.fillText(`${receipt.recipientName} · ${input.channelLabel}`, 68, iconY + 12);

  // Detail rows.
  ctx.strokeStyle = '#E2E8F0';
  ctx.beginPath();
  ctx.moveTo(36, 270);
  ctx.lineTo(WIDTH - 36, 270);
  ctx.stroke();
  let y = 296;
  for (const [label, value] of rows) {
    ctx.fillStyle = '#64748B';
    ctx.font = `500 13px ${FONT}`;
    ctx.fillText(label, 36, y);
    ctx.fillStyle = '#0F172A';
    ctx.font = `600 13px ${FONT}`;
    ctx.textAlign = 'right';
    ctx.fillText(fit(ctx, value, WIDTH - 180), WIDTH - 36, y);
    ctx.textAlign = 'left';
    y += 34;
  }

  ctx.fillStyle = '#94A3B8';
  ctx.font = `500 11px ${FONT}`;
  ctx.textAlign = 'center';
  ctx.fillText(
    $localize`:@@receipt.png.disclaimer:Simulated THB wallet — not a real bank transfer`,
    WIDTH / 2,
    height - 44,
  );
  ctx.textAlign = 'left';
  return canvas;
}

/** Triggers a browser download of the canvas as a PNG file. */
export function downloadCanvas(canvas: HTMLCanvasElement, fileName: string): Promise<void> {
  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => {
      if (!blob) {
        reject(new Error('Could not create the image.'));
        return;
      }
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = fileName;
      document.body.appendChild(link);
      link.click();
      link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      resolve();
    }, 'image/png');
  });
}

/** Same formatter as the ThbCurrencyPipe, so the PNG shows exactly what the page shows. */
function money(value: number | string): string {
  return formatThb(value, { display: 'none' });
}

function fit(ctx: CanvasRenderingContext2D, text: string, maxWidth: number): string {
  if (ctx.measureText(text).width <= maxWidth) {
    return text;
  }
  let cut = text;
  while (cut.length > 1 && ctx.measureText(`${cut}…`).width > maxWidth) {
    cut = cut.slice(0, -1);
  }
  return `${cut}…`;
}

function roundRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number,
  fill: string | CanvasGradient,
  topOnly = false,
): void {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  if (topOnly) {
    ctx.lineTo(x + w, y + h);
    ctx.lineTo(x, y + h);
  } else {
    ctx.lineTo(x + w, y + h - r);
    ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
    ctx.lineTo(x + r, y + h);
    ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  }
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
  ctx.fillStyle = fill;
  ctx.fill();
}

/** Injectable wrapper so components can be tested without drawing or downloading. */
@Injectable({ providedIn: 'root' })
export class ReceiptImageService {
  /** Loads an icon for drawing; resolves null on error or after 2 s so saving never hangs. */
  loadIcon(src: string): Promise<HTMLImageElement | null> {
    return new Promise((resolve) => {
      const img = new Image();
      const timer = setTimeout(() => resolve(null), 2000);
      img.onload = () => {
        clearTimeout(timer);
        resolve(img);
      };
      img.onerror = () => {
        clearTimeout(timer);
        resolve(null);
      };
      img.src = src;
    });
  }

  draw(input: ReceiptImageInput): HTMLCanvasElement {
    return drawReceipt(input);
  }

  download(canvas: HTMLCanvasElement, fileName: string): Promise<void> {
    return downloadCanvas(canvas, fileName);
  }

  /** PNG bytes of the canvas (prepared ahead so Save As / Share can run inside the click's activation). */
  toPng(canvas: HTMLCanvasElement): Promise<Blob> {
    return new Promise((resolve, reject) =>
      canvas.toBlob(
        (blob) => (blob ? resolve(blob) : reject(new Error('Could not create the image.'))),
        'image/png',
      ),
    );
  }
}
