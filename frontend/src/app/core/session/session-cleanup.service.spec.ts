import { describe, expect, it, vi } from 'vitest';
import { SessionCleanupService } from './session-cleanup.service';

describe('SessionCleanupService', () => {
  it('runs every registered callback', () => {
    const cleanup = new SessionCleanupService();
    const first = vi.fn();
    const second = vi.fn();
    cleanup.register(first);
    cleanup.register(second);

    cleanup.clearAll();

    expect(first).toHaveBeenCalledOnce();
    expect(second).toHaveBeenCalledOnce();
  });

  it('does not run a callback after it was unregistered', () => {
    const cleanup = new SessionCleanupService();
    const callback = vi.fn();
    const unregister = cleanup.register(callback);

    unregister();
    cleanup.clearAll();

    expect(callback).not.toHaveBeenCalled();
  });

  it('keeps running the other callbacks when one throws', () => {
    const cleanup = new SessionCleanupService();
    const after = vi.fn();
    const error = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    cleanup.register(() => {
      throw new Error('boom');
    });
    cleanup.register(after);

    expect(() => cleanup.clearAll()).not.toThrow();
    expect(after).toHaveBeenCalledOnce();
    error.mockRestore();
  });
});
