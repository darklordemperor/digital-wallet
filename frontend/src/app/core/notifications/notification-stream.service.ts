import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { LiveNotification } from '../models/wallet.models';

@Injectable({ providedIn: 'root' })
export class NotificationStreamService {
  private readonly auth = inject(AuthService);

  private readonly latestSignal = signal<LiveNotification | null>(null);
  readonly latestNotification = this.latestSignal.asReadonly();

  private abortController: AbortController | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private active = false;

  connect(): void {
    if (this.active || typeof fetch === 'undefined') {
      return;
    }
    this.active = true;
    void this.openStream();
  }

  disconnect(): void {
    this.active = false;
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    this.abortController?.abort();
    this.abortController = null;
  }

  dismiss(): void {
    this.latestSignal.set(null);
  }

  private async openStream(): Promise<void> {
    if (!this.active) {
      return;
    }
    if (!this.auth.isAuthenticated()) {
      return;
    }
    this.abortController = new AbortController();
    try {
      const token =
        this.auth.accessToken() ?? (await firstValueFrom(this.auth.refresh())).accessToken;
      if (!this.active) {
        return;
      }
      const response = await fetch('/api/v1/notifications/stream', {
        headers: {
          Authorization: `Bearer ${token}`,
          Accept: 'text/event-stream',
        },
        signal: this.abortController.signal,
      });

      if (response.status === 401) {
        // This is not an HttpClient call, so nothing else renews an expired token.
        await firstValueFrom(this.auth.refresh());
      }
      if (!response.ok || !response.body) {
        this.scheduleReconnect();
        return;
      }

      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (this.active) {
        const { done, value } = await reader.read();
        if (done) {
          break;
        }
        buffer += decoder.decode(value, { stream: true });
        const blocks = buffer.split('\n\n');
        buffer = blocks.pop() ?? '';
        for (const block of blocks) {
          this.handleSseBlock(block);
        }
      }
      this.scheduleReconnect();
    } catch {
      if (this.active) {
        this.scheduleReconnect();
      }
    }
  }

  private handleSseBlock(block: string): void {
    let eventName = 'message';
    const dataLines: string[] = [];

    for (const rawLine of block.split('\n')) {
      const line = rawLine.trimEnd();
      if (line.startsWith('event:')) {
        eventName = line.slice('event:'.length).trim();
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice('data:'.length).trim());
      }
    }

    if (eventName !== 'transfer-received' || dataLines.length === 0) {
      return;
    }
    try {
      const parsed = JSON.parse(dataLines.join('\n')) as LiveNotification;
      this.latestSignal.set(parsed);
    } catch {
      // Ignore malformed SSE frame
    }
  }

  private scheduleReconnect(): void {
    if (!this.active || !this.auth.isAuthenticated()) {
      return;
    }
    this.reconnectTimer = setTimeout(() => {
      void this.openStream();
    }, 3000);
  }
}
