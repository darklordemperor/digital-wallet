import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { GlobalErrorHandler, isChunkLoadError } from './global-error-handler';
import { ToastService } from './toast.service';

describe('GlobalErrorHandler', () => {
  let handler: GlobalErrorHandler;
  let toasts: ToastService;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [GlobalErrorHandler] });
    handler = TestBed.inject(GlobalErrorHandler);
    toasts = TestBed.inject(ToastService);
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
  });

  afterEach(() => vi.restoreAllMocks());

  it('recognises lazy chunk load failures from different bundlers', () => {
    expect(
      isChunkLoadError(new Error('Failed to fetch dynamically imported module: /chunk-ABC.js')),
    ).toBe(true);
    expect(isChunkLoadError(new TypeError('Importing a module script failed.'))).toBe(true);
    expect(isChunkLoadError(new Error('Cannot read properties of undefined'))).toBe(false);
  });

  it('logs and tells the user about an unexpected error instead of failing silently', () => {
    handler.handleError(new Error('Cannot read properties of undefined'));

    expect(console.error).toHaveBeenCalled();
    expect(toasts.toasts()[0].message).toContain('Something went wrong');
  });

  it('unwraps promise rejections', () => {
    handler.handleError({ rejection: new Error('async boom') });

    expect(console.error).toHaveBeenCalledWith(new Error('async boom'));
  });

  it('does not toast HTTP errors (the interceptor or component reports them)', () => {
    handler.handleError(new HttpErrorResponse({ status: 500 }));

    expect(toasts.toasts()).toHaveLength(0);
  });

  it('does not reload in a loop when a chunk keeps failing', () => {
    // A reload happened moments ago: show a message instead of reloading again.
    sessionStorage.setItem('wallet.chunk-reload-at', String(Date.now()));

    handler.handleError(new Error('Failed to fetch dynamically imported module: /chunk-X.js'));

    expect(toasts.toasts()[0].message).toContain('new version');
  });
});
