import {NativeModules} from 'react-native';
import jose from 'node-jose';
import {Buffer} from 'buffer';
import base64url from 'base64url';
import {sha256} from '@noble/hashes/sha256';
import {
  DEVICE_INTEGRITY_ENDPOINT,
  PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER,
} from 'react-native-dotenv';
import {isAndroid, isIOS} from '../constants';
import {isHardwareKeystoreExists} from '../cryptoutil/cryptoUtil';
import convertDerToRsFormat from '../cryptoutil/signFormatConverter';
import {appAttest, hasAppAttestModule, resetAppAttestKey} from './AppAttest';

/**
 * Proves to mimoto that a get-token call comes from a genuine Inji Wallet install.
 *
 * Once per install (and per mimoto), the wallet registers a hardware-backed EC P-256 device key with a
 * platform attestation requested for base64url(SHA-256(nonce + JWK thumbprint)): a Play Integrity verdict
 * on Android, an App Attest attestation on iOS. Every get-token call through mimoto then carries a
 * short-lived JWT signed by that key in the X-Inji-Device-Proof header.
 * The device key lives in RNSecureKeystoreModule: the hardware keystore on Android, the Secure Enclave on iOS.
 * See mimoto docs/WalletDeviceAttestation.md.
 */

export const DEVICE_PROOF_HEADER = 'X-Inji-Device-Proof';
export const DEVICE_NOT_REGISTERED = 'device_not_registered';

const DEVICE_KEY_ALIAS = 'inji-device-attestation-es256';
const REGISTRATION_KEY_PREFIX = 'deviceAttestationRegistration:';
const PROOF_TYPE = 'device-proof+jwt';
const PROOF_LIFETIME_SECONDS = 60;
const GET_TOKEN_PATH = /^(.*?)\/(?:v2\/)?get-token\/[^/?#]+/;

type DeviceKey = {
  publicJwk: {kty: string; crv: string; x: string; y: string};
  thumbprint: string;
};

const inFlightRegistrations = new Map<string, Promise<void>>();

/**
 * @returns mimoto's base URL (scheme, host and context path) when the token endpoint is mimoto's
 * get-token proxy, otherwise null
 */
export function mimotoBaseFromTokenEndpoint(
  tokenEndpoint: string,
): string | null {
  const match = GET_TOKEN_PATH.exec(tokenEndpoint ?? '');
  return match ? match[1] : null;
}

/**
 * Where the device key is registered and proof nonces come from: DEVICE_INTEGRITY_ENDPOINT, which must be the
 * service that verifies the proofs.
 * @returns null when no endpoint is configured, or when the token endpoint is not mimoto's get-token proxy,
 * as only those calls carry a proof
 */
export function deviceIntegrityEndpoint(
  tokenEndpoint: string,
  configuredEndpoint: string | undefined = DEVICE_INTEGRITY_ENDPOINT,
): string | null {
  if (!mimotoBaseFromTokenEndpoint(tokenEndpoint)) {
    return null;
  }
  return trimEndpoint(configuredEndpoint) || null;
}

function trimEndpoint(endpoint: string | undefined): string {
  return endpoint?.trim().replace(/\/+$/, '') ?? '';
}

export function isDeviceAttestationSupported(): boolean {
  if (isIOS()) {
    return hasAppAttestModule() && !!NativeModules.RNSecureKeystoreModule;
  }
  return (
    isAndroid() &&
    isHardwareKeystoreExists &&
    !!NativeModules.RNPlayIntegrityModule &&
    !!NativeModules.RNSecureKeystoreModule
  );
}

/**
 * The value the Play Integrity verdict must be requested with, binding it to the nonce and the device key.
 */
export function integrityNonce(nonce: string, thumbprint: string): string {
  return base64url(Buffer.from(sha256(nonce + thumbprint)));
}

async function devicePublicKeyPem(): Promise<string> {
  const {RNSecureKeystoreModule} = NativeModules;
  let publicKeyPem: string | null = null;
  try {
    publicKeyPem = await RNSecureKeystoreModule.retrieveKey(DEVICE_KEY_ALIAS);
  } catch {
    publicKeyPem = null;
  }
  if (!publicKeyPem) {
    // Not gated by biometrics: the key only proves the app install, it unlocks no user data
    publicKeyPem = await RNSecureKeystoreModule.generateKeyPair(
      'ES256',
      DEVICE_KEY_ALIAS,
      false,
      0,
    );
  }
  return publicKeyPem as string;
}

async function deviceKey(): Promise<DeviceKey> {
  const key = await jose.JWK.asKey(await devicePublicKeyPem(), 'pem');
  const {kty, crv, x, y} = key.toJSON() as DeviceKey['publicJwk'];
  const thumbprint = base64url(Buffer.from(await key.thumbprint('SHA-256')));
  return {publicJwk: {kty, crv, x, y}, thumbprint};
}

async function fetchNonce(endpoint: string): Promise<string> {
  const response = await fetch(`${endpoint}/device/nonce`, {method: 'GET'});
  if (!response.ok) {
    throw new Error(
      `Device nonce request failed with status ${response.status}`,
    );
  }
  const {nonce} = await response.json();
  if (!nonce) {
    throw new Error('Device nonce response has no nonce');
  }
  return nonce;
}

async function registeredThumbprint(endpoint: string): Promise<string | null> {
  try {
    const data = await NativeModules.RNSecureKeystoreModule.getData(
      REGISTRATION_KEY_PREFIX + endpoint,
    );
    // iOS getData returns [privateKey, publicKey] and storeData keeps the value as the public key
    const value = Array.isArray(data) ? (isIOS() ? data[1] : data[0]) : null;
    return value ? value : null;
  } catch {
    return null;
  }
}

// Play Integrity codes Google says to retry with exponential backoff (TOO_MANY_REQUESTS, GOOGLE_SERVER_UNAVAILABLE,
// CLIENT_TRANSIENT_ERROR, INTERNAL_ERROR), and App Attest's serverUnavailable, which Apple says to retry with the same key
const RETRYABLE_ATTESTATION_ERRORS = new Set([
  '-8',
  '-12',
  '-17',
  '-100',
  'SERVER_UNAVAILABLE',
]);
const ATTESTATION_RETRY_DELAYS_MS = [1000, 3000];

async function withAttestationRetry<T>(attest: () => Promise<T>): Promise<T> {
  for (let retry = 0; ; retry++) {
    try {
      return await attest();
    } catch (error) {
      const code = String((error as {code?: unknown})?.code ?? '');
      if (
        !RETRYABLE_ATTESTATION_ERRORS.has(code) ||
        retry >= ATTESTATION_RETRY_DELAYS_MS.length
      ) {
        throw error;
      }
      await new Promise(resolve =>
        setTimeout(resolve, ATTESTATION_RETRY_DELAYS_MS[retry]),
      );
    }
  }
}

/**
 * The platform attestation for the integrity nonce: a Play Integrity token on Android, a base64
 * App Attest attestation object on iOS (its clientDataHash is SHA-256 of the integrity nonce).
 */
async function platformAttestation(
  challenge: string,
): Promise<{platform: 'ANDROID' | 'IOS'; integrityToken: string}> {
  if (isIOS()) {
    const {attestation} = await withAttestationRetry(() =>
      appAttest(challenge),
    );
    return {platform: 'IOS', integrityToken: attestation};
  }
  const integrityToken = await withAttestationRetry(() =>
    NativeModules.RNPlayIntegrityModule.requestIntegrityToken(
      challenge,
      PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER ?? '',
    ),
  );
  return {platform: 'ANDROID', integrityToken};
}

async function register(endpoint: string, key: DeviceKey) {
  const nonce = await fetchNonce(endpoint);
  const {platform, integrityToken} = await platformAttestation(
    integrityNonce(nonce, key.thumbprint),
  );
  const response = await fetch(`${endpoint}/device/register`, {
    method: 'POST',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({
      platform,
      nonce,
      public_key_jwk: key.publicJwk,
      integrity_token: integrityToken,
    }),
  });
  if (response.status !== 201) {
    const errorText = await response.text();
    if (platform === 'IOS' && errorText.includes('attestation_failed')) {
      // Apple: a key whose attestation is rejected should not be reused; the next attempt makes a new one
      await resetAppAttestKey().catch(() => undefined);
    }
    throw new Error(
      `Device registration failed with status ${response.status}: ${errorText}`,
    );
  }
  await NativeModules.RNSecureKeystoreModule.storeData(
    REGISTRATION_KEY_PREFIX + endpoint,
    key.thumbprint,
  );
}

/**
 * Registers the device key with this device integrity endpoint unless it already is. Concurrent callers share one registration.
 */
export async function ensureRegistered(endpoint: string): Promise<void> {
  const key = await deviceKey();
  if ((await registeredThumbprint(endpoint)) === key.thumbprint) {
    return;
  }
  let pending = inFlightRegistrations.get(endpoint);
  if (!pending) {
    pending = register(endpoint, key).finally(() =>
      inFlightRegistrations.delete(endpoint),
    );
    inFlightRegistrations.set(endpoint, pending);
  }
  await pending;
}

let backgroundRegistration: Promise<void> | null = null;


export function registerDeviceInBackground(
  configuredEndpoint: string | undefined = DEVICE_INTEGRITY_ENDPOINT,
): Promise<void> {
  const endpoint = trimEndpoint(configuredEndpoint);
  if (!backgroundRegistration && endpoint && isDeviceAttestationSupported()) {
    backgroundRegistration = ensureRegistered(endpoint).catch(error =>
      console.warn('Background device registration failed:', error),
    );
  }
  return backgroundRegistration ?? Promise.resolve();
}

/**
 * Forgets that this device integrity endpoint knows the device key, e.g. after it answers device_not_registered.
 */
export async function forgetRegistration(endpoint: string): Promise<void> {
  await NativeModules.RNSecureKeystoreModule.storeData(
    REGISTRATION_KEY_PREFIX + endpoint,
    '',
  );
}

async function signEs256(signingInput: string): Promise<string> {
  const input = Buffer.from(signingInput, 'utf8').toString('base64');
  const derBase64: string =
    await NativeModules.RNSecureKeystoreModule.signBytes(
      'ES256',
      DEVICE_KEY_ALIAS,
      input,
    );
  const der = Buffer.from(derBase64.replace(/\n/g, ''), 'base64');
  return base64url.fromBase64(convertDerToRsFormat(der));
}

/**
 * Builds the device proof for one get-token request. The proof is bound to a fresh nonce from the device integrity
 * endpoint, the request method and URL, and the exact form body, so it cannot be replayed or moved onto another
 * request.
 */
export async function buildDeviceProof(
  integrityEndpoint: string,
  tokenEndpoint: string,
  formBody: string,
): Promise<string> {
  if (!mimotoBaseFromTokenEndpoint(tokenEndpoint)) {
    throw new Error('Token endpoint is not a mimoto get-token endpoint');
  }
  const key = await deviceKey();
  const nonce = await fetchNonce(integrityEndpoint);
  const iat = Math.floor(Date.now() / 1000);
  const header = {alg: 'ES256', typ: PROOF_TYPE, kid: key.thumbprint};
  const claims = {
    nonce,
    htm: 'POST',
    htu: tokenEndpoint.split(/[?#]/)[0],
    iat,
    exp: iat + PROOF_LIFETIME_SECONDS,
    req_hash: base64url(Buffer.from(sha256(formBody))),
  };
  const signingInput = `${base64url(JSON.stringify(header))}.${base64url(
    JSON.stringify(claims),
  )}`;
  return `${signingInput}.${await signEs256(signingInput)}`;
}
