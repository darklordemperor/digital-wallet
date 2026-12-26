import { afterEach, describe, expect, it, vi } from 'vitest';
import { createPasskey, toBytes, toText, signWithPasskey } from './passkeys';

describe('passkeys', () => {
  const bytes = (...values: number[]): ArrayBuffer => Uint8Array.from(values).buffer;

  afterEach(() => vi.unstubAllGlobals());

  it('converts bytes to base64url without padding and back', () => {
    expect(toText(bytes(251, 255, 0, 1))).toBe('-_8AAQ');
    expect([...toBytes('-_8AAQ')]).toEqual([251, 255, 0, 1]);
  });

  it('gives the browser bytes and the server text when a passkey is made', async () => {
    const create = vi.fn().mockResolvedValue({
      id: 'AQI',
      rawId: bytes(1, 2),
      type: 'public-key',
      response: { clientDataJSON: bytes(3), attestationObject: bytes(4) },
    });
    vi.stubGlobal('navigator', { credentials: { create } });

    const result = await createPasskey({
      rp: { id: 'localhost', name: 'Digital Wallet' },
      user: { id: 'BQY', name: 'a@example.com', displayName: 'A' },
      challenge: 'Bwg',
      pubKeyCredParams: [{ type: 'public-key', alg: -7 }],
      timeout: 1000,
      excludeCredentials: [{ type: 'public-key', id: 'CQ' }],
      authenticatorSelection: { residentKey: 'required', userVerification: 'required' },
      attestation: 'none',
    });

    const options = create.mock.calls[0][0].publicKey;
    expect([...options.challenge]).toEqual([7, 8]);
    expect([...options.user.id]).toEqual([5, 6]);
    expect([...options.excludeCredentials[0].id]).toEqual([9]);
    expect(result).toEqual({
      id: 'AQI',
      rawId: 'AQI',
      type: 'public-key',
      response: { clientDataJSON: 'Aw', attestationObject: 'BA' },
      clientExtensionResults: {},
    });
  });

  it('returns the signature when a passkey is used', async () => {
    const get = vi.fn().mockResolvedValue({
      id: 'AQI',
      rawId: bytes(1, 2),
      type: 'public-key',
      response: {
        clientDataJSON: bytes(3),
        authenticatorData: bytes(4),
        signature: bytes(5),
        userHandle: bytes(6),
      },
    });
    vi.stubGlobal('navigator', { credentials: { get } });

    const result = await signWithPasskey({
      challenge: 'Bwg',
      timeout: 1000,
      rpId: 'localhost',
      userVerification: 'required',
    });

    expect(result['response']).toEqual({
      clientDataJSON: 'Aw',
      authenticatorData: 'BA',
      signature: 'BQ',
      userHandle: 'Bg',
    });
  });
});
