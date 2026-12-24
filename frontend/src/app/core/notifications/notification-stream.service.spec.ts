import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../auth/auth.service';
import { NotificationStreamService } from './notification-stream.service';

const RECONNECT_MS = 3000;

function sseResponse(...chunks: string[]): Response {
  const encoder = new TextEncoder();
  return new Response(
    new ReadableStream<Uint8Array>({
      start(controller) {
        chunks.forEach((chunk) => controller.enqueue(encoder.encode(chunk)));
        controller.close();
      },
    }),
  );
}

describe('NotificationStreamService', () => {
  const token = signal<string | null>('access-1');
  const signedIn = signal(true);
  const refresh = vi.fn(() => {
    token.set('renewed');
    return of({ accessToken: 'renewed' });
  });
  let fetchMock: ReturnType<typeof vi.fn>;
  let stream: NotificationStreamService;

  beforeEach(() => {
    vi.useFakeTimers();
    token.set('access-1');
    signedIn.set(true);
    refresh.mockClear();
    fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    TestBed.configureTestingModule({
      providers: [
        {
          provide: AuthService,
          useValue: { accessToken: token, isAuthenticated: signedIn, refresh },
        },
      ],
    });
    stream = TestBed.inject(NotificationStreamService);
  });

  afterEach(() => {
    stream.disconnect();
    vi.unstubAllGlobals();
    vi.useRealTimers();
  });

  it('publishes a transfer event split across network chunks', async () => {
    fetchMock.mockResolvedValue(
      sseResponse('event: transfer-received\nda', 'ta: {"id":"n-1","amount":50}\n\n'),
    );
    stream.connect();
    await vi.advanceTimersByTimeAsync(0);

    expect(stream.latestNotification()).toEqual({ id: 'n-1', amount: 50 });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/v1/notifications/stream');
    expect(init.headers.Authorization).toBe('Bearer access-1');

    stream.dismiss();
    expect(stream.latestNotification()).toBeNull();
  });

  it('ignores heartbeats, other events and malformed data', async () => {
    fetchMock.mockResolvedValue(
      sseResponse(
        ': ping\n\n',
        'event: other\ndata: {"id":"n-2"}\n\n',
        'event: transfer-received\ndata: {broken\n\n',
      ),
    );
    stream.connect();
    await vi.advanceTimersByTimeAsync(0);
    expect(stream.latestNotification()).toBeNull();
  });

  it('opens one stream however often connect is called', async () => {
    fetchMock.mockReturnValue(new Promise(() => undefined));
    stream.connect();
    stream.connect();
    await vi.advanceTimersByTimeAsync(0);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it.each([
    ['the server closes the stream', () => Promise.resolve(sseResponse())],
    ['the server answers with an error', () => Promise.resolve(new Response('', { status: 503 }))],
    ['the network fails', () => Promise.reject(new TypeError('offline'))],
  ])('reconnects with the current token after %s', async (_case, firstResult) => {
    fetchMock.mockImplementationOnce(firstResult).mockReturnValue(new Promise(() => undefined));
    stream.connect();
    await vi.advanceTimersByTimeAsync(0);
    expect(fetchMock).toHaveBeenCalledTimes(1);

    token.set('access-2');
    await vi.advanceTimersByTimeAsync(RECONNECT_MS);
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[1][1].headers.Authorization).toBe('Bearer access-2');
  });

  it('gets a token first after a page reload', async () => {
    token.set(null);
    fetchMock.mockReturnValue(new Promise(() => undefined));
    stream.connect();
    await vi.advanceTimersByTimeAsync(0);
    expect(fetchMock.mock.calls[0][1].headers.Authorization).toBe('Bearer renewed');
  });

  it('renews an expired token before it reconnects', async () => {
    fetchMock
      .mockResolvedValueOnce(new Response('', { status: 401 }))
      .mockReturnValue(new Promise(() => undefined));
    stream.connect();
    await vi.advanceTimersByTimeAsync(RECONNECT_MS);
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(fetchMock.mock.calls[1][1].headers.Authorization).toBe('Bearer renewed');
  });

  it('aborts the request and cancels the reconnect on disconnect', async () => {
    fetchMock.mockResolvedValueOnce(sseResponse());
    stream.connect();
    await vi.advanceTimersByTimeAsync(0);
    const signalUsed: AbortSignal = fetchMock.mock.calls[0][1].signal;

    stream.disconnect();
    await vi.advanceTimersByTimeAsync(RECONNECT_MS * 2);
    expect(signalUsed.aborted).toBe(true);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('does not open or retry a stream without a session', async () => {
    signedIn.set(false);
    stream.connect();
    await vi.advanceTimersByTimeAsync(RECONNECT_MS);
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
