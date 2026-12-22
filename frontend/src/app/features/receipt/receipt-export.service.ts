import { Injectable, inject } from '@angular/core';
import { BROWSER_WINDOW } from '../../core/permissions/browser-window';

/** What happened, so the UI can tell "you cancelled" apart from "not allowed" and real errors. */
export type ExportOutcome = 'done' | 'cancelled' | 'denied' | 'unsupported' | 'failed';

interface SaveFilePickerWindow {
  showSaveFilePicker(options: {
    suggestedName: string;
    types: { description: string; accept: Record<string, string[]> }[];
  }): Promise<FileSystemFileHandle>;
}

/**
 * "Save as…" (File System Access API) and "Share" (Web Share API with files) for the prepared receipt PNG.
 * Both must be called straight from the click handler: the browser only allows them during the short
 * user activation that follows a click, so the PNG is rendered beforehand, never awaited in between.
 * Neither falls back to a download by itself; the component keeps the plain download button for that.
 */
@Injectable({ providedIn: 'root' })
export class ReceiptExportService {
  private readonly win = inject(BROWSER_WINDOW);

  async saveAs(png: Blob, fileName: string): Promise<ExportOutcome> {
    const picker = this.win as unknown as Partial<SaveFilePickerWindow> | null;
    if (typeof picker?.showSaveFilePicker !== 'function') {
      return 'unsupported';
    }
    try {
      const handle = await picker.showSaveFilePicker({
        suggestedName: fileName,
        types: [{ description: 'PNG image', accept: { 'image/png': ['.png'] } }],
      });
      const writable = await handle.createWritable();
      try {
        await writable.write(png);
      } finally {
        await writable.close();
      }
      return 'done';
    } catch (error) {
      return classify(error);
    }
  }

  canShare(png: Blob, fileName: string): boolean {
    const nav = this.win?.navigator;
    if (typeof nav?.share !== 'function' || typeof nav.canShare !== 'function') {
      return false;
    }
    return nav.canShare({ files: [toFile(png, fileName)] });
  }

  async share(png: Blob, fileName: string, title: string): Promise<ExportOutcome> {
    if (!this.canShare(png, fileName)) {
      return 'unsupported';
    }
    try {
      await this.win!.navigator.share({ files: [toFile(png, fileName)], title });
      return 'done';
    } catch (error) {
      return classify(error);
    }
  }
}

function toFile(png: Blob, fileName: string): File {
  return new File([png], fileName, { type: 'image/png' });
}

function classify(error: unknown): ExportOutcome {
  const name = (error as { name?: string } | null)?.name;
  if (name === 'AbortError') {
    return 'cancelled';
  }
  if (name === 'NotAllowedError' || name === 'SecurityError') {
    return 'denied';
  }
  return 'failed';
}
