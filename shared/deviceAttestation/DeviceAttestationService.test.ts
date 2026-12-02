import {
  createHash,
  createPublicKey,
  generateKeyPairSync,
  sign,
  verify,
} from 'crypto';
import {NativeModules} from 'react-native';

let mockPlatform: 'android' | 'ios' = 'android';
jest.mock('../constants', () => ({
  ...jest.requireActual('../constants'),
  isAndroid: () => mockPlatform === 'android',
  isIOS: () => mockPlatform === 'ios',
}));

import {
  buildDeviceProof,
  deviceIntegrityEndpoint,
  ensureRegistered,
  forgetRegistration,
  integrityNonce,
  isDeviceAttestationSupported,
  mimotoBaseFromTokenEndpoint,
} from './DeviceAttestationService';

const MIMOTO = 'https://api.example.net/v1/mimoto';
const TOKEN_ENDPOINT = `${MIMOTO}/v2/get-token/issuerX`;

const b64url = (buf: Buffer) => buf.toString('base64url');
const sha256b64url = (input: string) =>
  b64url(createHash('sha256').update(input, 'utf8').digest());

describe('DeviceAttestationService', () => {
  const {publicKey, privateKey} = generateKeyPairSync('ec', {
    namedCurve: 'P-256',
  });
  const publicPem = publicKey.export({type: 'spki', format: 'pem'}).toString();
  const jwk = createPublicKey(publicPem).export({format: 'jwk'}) as any;
  // RFC 7638: required members only, lexicographic order, no whitespace
  const expectedThumbprint = sha256b64url(
    JSON.stringify({crv: jwk.crv, kty: jwk.kty, x: jwk.x, y: jwk.y}),
  );

  let keystoreHasKey: boolean;
  let stored: Map<string, string>;
  let nonces: string[];
  let fetchMock: jest.Mock;
  let requestIntegrityToken: jest.Mock;

  beforeEach(() => {
    mockPlatform = 'android';
    keystoreHasKey = false;
    stored = new Map();
    nonces = [
      'nonce-1-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
      'nonce-2-BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB',
      'nonce-3',
      'nonce-4',
    ];
    requestIntegrityToken = jest.fn().mockResolvedValue('integrity-token');
    (NativeModules as any).RNPlayIntegrityModule = {requestIntegrityToken};
    (NativeModules as any).RNSecureKeystoreModule = {
      ...(NativeModules as any).RNSecureKeystoreModule,
      retrieveKey: jest.fn(async () => {
        if (!keystoreHasKey) {
          throw new Error('key not found');
        }
        return publicPem;
      }),
      generateKeyPair: jest.fn(() => {
        keystoreHasKey = true;
        return publicPem;
      }),
      signBytes: jest.fn(async (_alg: string, _alias: string, b64: string) =>
        sign('sha256', Buffer.from(b64, 'base64'), privateKey).toString(
          'base64',
        ),
      ),
      // Android returns [value, ...]; iOS returns [privateKey, publicKey] with the value as public key
      getData: jest.fn(async (key: string) =>
        mockPlatform === 'ios'
          ? ['', stored.get(key) ?? '']
          : [stored.get(key) ?? '', ''],
      ),
      storeData: jest.fn(async (key: string, value: string) => {
        stored.set(key, value);
        return 'success';
      }),
    };
    fetchMock = jest.fn(async (url: string) => {
      if (url.endsWith('/device/nonce')) {
        return {
          ok: true,
          status: 200,
          json: async () => ({nonce: nonces.shift(), expires_in: 120}),
        };
      }
      if (url.endsWith('/device/register')) {
        return {ok: true, status: 201, text: async () => ''};
      }
      throw new Error(`unexpected ${url}`);
    });
    global.fetch = fetchMock as any;
  });

  const registerCalls = () =>
    fetchMock.mock.calls.filter(([url]) => url.endsWith('/device/register'));

  it('extracts the mimoto base only from get-token endpoints', () => {
    expect(mimotoBaseFromTokenEndpoint(`${MIMOTO}/v2/get-token/issuerX`)).toBe(
      MIMOTO,
    );
    expect(mimotoBaseFromTokenEndpoint(`${MIMOTO}/get-token/issuerX?x=1`)).toBe(
      MIMOTO,
    );
    expect(
      mimotoBaseFromTokenEndpoint('https://as.example.com/oauth/token'),
    ).toBeNull();
    expect(mimotoBaseFromTokenEndpoint('')).toBeNull();
  });

  it('has no device integrity endpoint when none is configured', () => {
    expect(deviceIntegrityEndpoint(TOKEN_ENDPOINT, '')).toBeNull();
    expect(deviceIntegrityEndpoint(TOKEN_ENDPOINT, undefined)).toBeNull();
  });

  it('uses the configured device integrity endpoint without a trailing slash', () => {
    // A separate attestation service in front of the same mimoto
    const configured = 'https://integrity.example.net/v1/mimoto/';

    expect(deviceIntegrityEndpoint(TOKEN_ENDPOINT, configured)).toBe(
      'https://integrity.example.net/v1/mimoto',
    );
  });

  it('has no device integrity endpoint for token endpoints other than mimoto get-token', () => {
    expect(
      deviceIntegrityEndpoint(
        'https://as.example.com/oauth/token',
        'https://integrity.example.net',
      ),
    ).toBeNull();
  });

  it('computes the integrity nonce exactly as mimoto expects', () => {
    expect(integrityNonce('n0nce', 'thumb')).toBe(
      sha256b64url('n0nce' + 'thumb'),
    );
  });

  it('registers a non-biometric P-256 key bound to the nonce and its thumbprint', async () => {
    await ensureRegistered(MIMOTO);

    expect(
      NativeModules.RNSecureKeystoreModule.generateKeyPair,
    ).toHaveBeenCalledWith('ES256', 'inji-device-attestation-es256', false, 0);
    expect(requestIntegrityToken).toHaveBeenCalledWith(
      sha256b64url(
        'nonce-1-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA' + expectedThumbprint,
      ),
      '',
    );
    const [url, init] = registerCalls()[0];
    expect(url).toBe(`${MIMOTO}/device/register`);
    expect(JSON.parse(init.body)).toEqual({
      platform: 'ANDROID',
      nonce: 'nonce-1-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
      public_key_jwk: {kty: 'EC', crv: 'P-256', x: jwk.x, y: jwk.y},
      integrity_token: 'integrity-token',
    });
  });

  it('does not register again once registered, and shares one registration between concurrent callers', async () => {
    await Promise.all([
      ensureRegistered(MIMOTO),
      ensureRegistered(MIMOTO),
      ensureRegistered(MIMOTO),
    ]);
    await ensureRegistered(MIMOTO);

    expect(registerCalls()).toHaveLength(1);
    expect(requestIntegrityToken).toHaveBeenCalledTimes(1);
  });

  it('registers separately with each mimoto', async () => {
    await ensureRegistered(MIMOTO);
    await ensureRegistered('https://other.example.net/v1/mimoto');

    expect(registerCalls()).toHaveLength(2);
  });

  it('registers again after the registration is forgotten', async () => {
    await ensureRegistered(MIMOTO);
    await forgetRegistration(MIMOTO);
    await ensureRegistered(MIMOTO);

    expect(registerCalls()).toHaveLength(2);
  });

  it('fails and stores nothing when mimoto rejects the registration', async () => {
    fetchMock.mockImplementation(async (url: string) =>
      url.endsWith('/device/nonce')
        ? {ok: true, status: 200, json: async () => ({nonce: 'n'})}
        : {
            ok: false,
            status: 400,
            text: async () => '{"error":"attestation_failed"}',
          },
    );

    await expect(ensureRegistered(MIMOTO)).rejects.toThrow(
      'attestation_failed',
    );
    expect(stored.size).toBe(0);
  });

  describe('when Play Integrity fails', () => {
    // Skips the backoff waits so the tests run instantly
    beforeEach(() => {
      jest.spyOn(global, 'setTimeout').mockImplementation(((
        callback: () => void,
      ) => {
        callback();
        return 0;
      }) as any);
    });

    afterEach(() => {
      jest.restoreAllMocks();
    });

    it('retries a transient error and registers with the token from the retry', async () => {
      // -12: GOOGLE_SERVER_UNAVAILABLE
      requestIntegrityToken
        .mockRejectedValueOnce(Object.assign(new Error('busy'), {code: '-12'}))
        .mockResolvedValueOnce('integrity-token-after-retry');

      await ensureRegistered(MIMOTO);

      expect(requestIntegrityToken).toHaveBeenCalledTimes(2);
      const [, init] = registerCalls()[0];
      expect(JSON.parse(init.body).integrity_token).toBe(
        'integrity-token-after-retry',
      );
    });

    it('gives up after two retries of a transient error and does not register', async () => {
      // -17: CLIENT_TRANSIENT_ERROR
      requestIntegrityToken.mockRejectedValue(
        Object.assign(new Error('transient'), {code: '-17'}),
      );

      await expect(ensureRegistered(MIMOTO)).rejects.toThrow('transient');
      expect(requestIntegrityToken).toHaveBeenCalledTimes(3);
      expect(registerCalls()).toHaveLength(0);
    });

    it('does not retry an error that a retry cannot fix', async () => {
      // -2: PLAY_STORE_NOT_FOUND
      requestIntegrityToken.mockRejectedValue(
        Object.assign(new Error('no play store'), {code: '-2'}),
      );

      await expect(ensureRegistered(MIMOTO)).rejects.toThrow('no play store');
      expect(requestIntegrityToken).toHaveBeenCalledTimes(1);
    });
  });

  describe('registering in the background', () => {
    const INTEGRITY_ENDPOINT = 'https://integrity.example.net/v1/mimoto';

    // A fresh copy of the service per test, as the once-per-app-run state lives in the module
    const freshService = (): typeof import('./DeviceAttestationService') => {
      let service = {} as typeof import('./DeviceAttestationService');
      jest.isolateModules(() => {
        /* eslint-disable @typescript-eslint/no-var-requires */
        Object.assign(require('react-native').NativeModules, NativeModules);
        service = require('./DeviceAttestationService');
        /* eslint-enable @typescript-eslint/no-var-requires */
      });
      return service;
    };

    it('registers once with the configured endpoint however often the app comes online', async () => {
      const service = freshService();

      await service.registerDeviceInBackground(`${INTEGRITY_ENDPOINT}/`);
      await service.registerDeviceInBackground(`${INTEGRITY_ENDPOINT}/`);

      expect(registerCalls()).toHaveLength(1);
      expect(registerCalls()[0][0]).toBe(
        `${INTEGRITY_ENDPOINT}/device/register`,
      );
    });

    it('does nothing in the background when no device integrity endpoint is configured', async () => {
      const service = freshService();

      await service.registerDeviceInBackground('');

      expect(fetchMock).not.toHaveBeenCalled();
    });

    it('only logs a failed background registration and does not try again in the same app run', async () => {
      const service = freshService();
      const warn = jest
        .spyOn(console, 'warn')
        .mockImplementation(() => undefined);
      fetchMock.mockImplementation(async (url: string) =>
        url.endsWith('/device/nonce')
          ? {ok: true, status: 200, json: async () => ({nonce: 'n'})}
          : {
              ok: false,
              status: 400,
              text: async () => '{"error":"attestation_failed"}',
            },
      );

      await expect(
        service.registerDeviceInBackground(INTEGRITY_ENDPOINT),
      ).resolves.toBe(undefined);
      await service.registerDeviceInBackground(INTEGRITY_ENDPOINT);

      expect(warn).toHaveBeenCalledWith(
        'Background device registration failed:',
        expect.any(Error),
      );
      expect(registerCalls()).toHaveLength(1);
      warn.mockRestore();
    });
  });

  it('builds a device proof that verifies with the device key and is bound to nonce, URL and body', async () => {
    keystoreHasKey = true;
    const body = 'grant_type=authorization_code&code=abc&code_verifier=v';

    const proof = await buildDeviceProof(
      MIMOTO,
      `${TOKEN_ENDPOINT}?ignored=1`,
      body,
    );

    const [h, p, s] = proof.split('.');
    expect(
      verify(
        'sha256',
        Buffer.from(`${h}.${p}`),
        {key: publicKey, dsaEncoding: 'ieee-p1363'},
        Buffer.from(s, 'base64url'),
      ),
    ).toBe(true);
    expect(JSON.parse(Buffer.from(h, 'base64url').toString())).toEqual({
      alg: 'ES256',
      typ: 'device-proof+jwt',
      kid: expectedThumbprint,
    });
    const claims = JSON.parse(Buffer.from(p, 'base64url').toString());
    expect(claims.nonce).toBe('nonce-1-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA');
    expect(claims.htm).toBe('POST');
    expect(claims.htu).toBe(TOKEN_ENDPOINT);
    expect(claims.req_hash).toBe(sha256b64url(body));
    expect(claims.exp - claims.iat).toBe(60);
    expect(
      NativeModules.RNSecureKeystoreModule.generateKeyPair,
    ).not.toHaveBeenCalled();
  });

  it('uses a fresh nonce for every proof', async () => {
    keystoreHasKey = true;
    const nonceOf = (proof: string) =>
      JSON.parse(Buffer.from(proof.split('.')[1], 'base64url').toString())
        .nonce;

    const first = await buildDeviceProof(MIMOTO, TOKEN_ENDPOINT, 'a=1');
    const second = await buildDeviceProof(MIMOTO, TOKEN_ENDPOINT, 'a=1');

    expect(nonceOf(first)).not.toBe(nonceOf(second));
  });

  it('refuses to build a proof for a non-mimoto endpoint', async () => {
    await expect(
      buildDeviceProof(MIMOTO, 'https://as.example.com/token', 'a=1'),
    ).rejects.toThrow();
  });

  it('reports unsupported when the Play Integrity module is missing', () => {
    expect(isDeviceAttestationSupported()).toBe(true);
    delete (NativeModules as any).RNPlayIntegrityModule;
    expect(isDeviceAttestationSupported()).toBe(false);
  });
  describe('on iOS', () => {
    let attest: jest.Mock;
    let resetKey: jest.Mock;

    beforeEach(() => {
      mockPlatform = 'ios';
      delete (NativeModules as any).RNPlayIntegrityModule;
      attest = jest.fn().mockResolvedValue({
        keyId: 'app-attest-key-id',
        attestation: 'o2NmbXQ=',
      });
      resetKey = jest.fn().mockResolvedValue(true);
      (NativeModules as any).RNAppAttestModule = {attest, resetKey};
    });

    afterEach(() => {
      delete (NativeModules as any).RNAppAttestModule;
      jest.restoreAllMocks();
    });

    it('is supported when the App Attest module is present, without Play Integrity', () => {
      expect(isDeviceAttestationSupported()).toBe(true);
      delete (NativeModules as any).RNAppAttestModule;
      expect(isDeviceAttestationSupported()).toBe(false);
    });

    it('registers the keystore Secure Enclave key with an App Attest attestation bound to the nonce and thumbprint', async () => {
      await ensureRegistered(MIMOTO);

      expect(
        NativeModules.RNSecureKeystoreModule.generateKeyPair,
      ).toHaveBeenCalledWith(
        'ES256',
        'inji-device-attestation-es256',
        false,
        0,
      );
      expect(attest).toHaveBeenCalledWith(
        sha256b64url(
          'nonce-1-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA' + expectedThumbprint,
        ),
      );
      const [, init] = registerCalls()[0];
      expect(JSON.parse(init.body)).toEqual({
        platform: 'IOS',
        nonce: 'nonce-1-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',
        public_key_jwk: {kty: 'EC', crv: 'P-256', x: jwk.x, y: jwk.y},
        integrity_token: 'o2NmbXQ=',
      });
    });

    it('reads the stored registration back from the iOS keystore and does not register again', async () => {
      await ensureRegistered(MIMOTO);
      await ensureRegistered(MIMOTO);

      expect(registerCalls()).toHaveLength(1);
      expect(attest).toHaveBeenCalledTimes(1);
    });

    it('resets the App Attest key when mimoto rejects the attestation', async () => {
      fetchMock.mockImplementation(async (url: string) =>
        url.endsWith('/device/nonce')
          ? {ok: true, status: 200, json: async () => ({nonce: 'n'})}
          : {
              ok: false,
              status: 400,
              text: async () => '{"error":"attestation_failed"}',
            },
      );

      await expect(ensureRegistered(MIMOTO)).rejects.toThrow(
        'attestation_failed',
      );
      expect(resetKey).toHaveBeenCalledTimes(1);
      expect(stored.size).toBe(0);
    });

    it('keeps the App Attest key when registration fails for another reason', async () => {
      fetchMock.mockImplementation(async (url: string) =>
        url.endsWith('/device/nonce')
          ? {ok: true, status: 200, json: async () => ({nonce: 'n'})}
          : {
              ok: false,
              status: 503,
              text: async () => '{"error":"server_unavailable"}',
            },
      );

      await expect(ensureRegistered(MIMOTO)).rejects.toThrow('503');
      expect(resetKey).not.toHaveBeenCalled();
    });

    it('retries App Attest when Apple is unavailable and registers with the later attestation', async () => {
      jest.spyOn(global, 'setTimeout').mockImplementation(((
        callback: () => void,
      ) => {
        callback();
        return 0;
      }) as any);
      attest
        .mockRejectedValueOnce(
          Object.assign(new Error('unavailable'), {code: 'SERVER_UNAVAILABLE'}),
        )
        .mockResolvedValueOnce({keyId: 'k', attestation: 'cmV0cnk='});

      await ensureRegistered(MIMOTO);

      expect(attest).toHaveBeenCalledTimes(2);
      const [, init] = registerCalls()[0];
      expect(JSON.parse(init.body).integrity_token).toBe('cmV0cnk=');
    });

    it('signs device proofs with the keystore Secure Enclave key', async () => {
      const proof = await buildDeviceProof(MIMOTO, TOKEN_ENDPOINT, 'a=1');

      const [h, p, sig] = proof.split('.');
      expect(
        verify(
          'sha256',
          Buffer.from(`${h}.${p}`),
          {key: publicKey, dsaEncoding: 'ieee-p1363'},
          Buffer.from(sig, 'base64url'),
        ),
      ).toBe(true);
      expect(
        NativeModules.RNSecureKeystoreModule.signBytes,
      ).toHaveBeenCalledWith(
        'ES256',
        'inji-device-attestation-es256',
        Buffer.from(`${h}.${p}`, 'utf8').toString('base64'),
      );
    });
  });
});
