import {NativeModules} from 'react-native';
import jose from 'node-jose';
import {Buffer} from 'buffer';
import base64url from 'base64url';
import {sha256} from '@noble/hashes/sha256';
import {DEVICE_INTEGRITY_ENDPOINT} from 'react-native-dotenv';
import {
  createSignatureECR1,
  isHardwareKeystoreExists,
} from '../cryptoutil/cryptoUtil';
import {API_URLS} from '../api';
import {attestDevice, discardRejectedAttestation} from './PlatformAttestation';

export const DEVICE_PROOF_HEADER = 'X-Inji-Device-Proof';
export const DEVICE_NOT_REGISTERED = 'device_not_registered';

const DEVICE_KEY_ALIAS = 'inji-device-integrity-es256';
const REGISTRATION_KEY = 'deviceIntegrityRegistration';
const PROOF_TYPE = 'device-proof+jwt';
const PROOF_LIFETIME_SECONDS = 60;

type DeviceKey = {
  publicJwk: {kty: string; crv: string; x: string; y: string};
  thumbprint: string;
};

let inFlightRegistration: Promise<void> | null = null;

export function deviceIntegrityEndpoint(
  configuredEndpoint: string | undefined = DEVICE_INTEGRITY_ENDPOINT,
): string | null {
  return configuredEndpoint?.trim().replace(/\/+$/, '') || null;
}

export function isDeviceIntegritySupported(): boolean {
  return isHardwareKeystoreExists;
}

export function integrityNonce(
  serverNonce: string,
  deviceKeyThumbprint: string,
): string {
  return base64url(Buffer.from(sha256(serverNonce + deviceKeyThumbprint)));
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
    publicKeyPem = await RNSecureKeystoreModule.generateKeyPair(
      'ES256',
      DEVICE_KEY_ALIAS,
      false,
      0,
    );
  }
  return publicKeyPem as string;
}

async function loadDeviceKey(): Promise<DeviceKey> {
  const publicKey = await jose.JWK.asKey(await devicePublicKeyPem(), 'pem');
  const {kty, crv, x, y} = publicKey.toJSON() as DeviceKey['publicJwk'];
  const thumbprint = base64url(
    Buffer.from(await publicKey.thumbprint('SHA-256')),
  );
  return {publicJwk: {kty, crv, x, y}, thumbprint};
}

async function fetchNonce(integrityEndpoint: string): Promise<string> {
  const nonceResponse = await fetch(
    API_URLS.deviceNonce.buildURL(integrityEndpoint),
    {method: API_URLS.deviceNonce.method},
  );
  if (!nonceResponse.ok) {
    throw new Error(
      `Device nonce request failed with status ${nonceResponse.status}`,
    );
  }
  const {nonce} = await nonceResponse.json();
  if (!nonce) {
    throw new Error('Device nonce response has no nonce');
  }
  return nonce;
}

type Registration = {endpoint: string; thumbprint: string};

async function readSavedRegistration(): Promise<Registration | null> {
  try {
    const [, registrationJson] =
      (await NativeModules.RNSecureKeystoreModule.getData(REGISTRATION_KEY)) ??
      [];
    return registrationJson
      ? (JSON.parse(registrationJson) as Registration)
      : null;
  } catch {
    return null;
  }
}

async function register(integrityEndpoint: string, deviceKey: DeviceKey) {
  const serverNonce = await fetchNonce(integrityEndpoint);
  const {platform, integrityToken} = await attestDevice(
    integrityNonce(serverNonce, deviceKey.thumbprint),
  );
  const registerResponse = await fetch(
    API_URLS.deviceRegister.buildURL(integrityEndpoint),
    {
      method: API_URLS.deviceRegister.method,
      headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({
        platform,
        nonce: serverNonce,
        public_key_jwk: deviceKey.publicJwk,
        integrity_token: integrityToken,
      }),
    },
  );
  if (registerResponse.status !== 201) {
    const registerErrorBody = await registerResponse.text();
    if (registerErrorBody.includes('attestation_failed')) {
      await discardRejectedAttestation().catch(() => undefined);
    }
    throw new Error(
      `Device registration failed with status ${registerResponse.status}: ${registerErrorBody}`,
    );
  }
  const newRegistration: Registration = {
    endpoint: integrityEndpoint,
    thumbprint: deviceKey.thumbprint,
  };
  await NativeModules.RNSecureKeystoreModule.storeData(
    REGISTRATION_KEY,
    JSON.stringify(newRegistration),
  );
}

export async function ensureRegistered(
  integrityEndpoint: string,
): Promise<void> {
  const deviceKey = await loadDeviceKey();
  const savedRegistration = await readSavedRegistration();
  if (
    savedRegistration?.endpoint === integrityEndpoint &&
    savedRegistration.thumbprint === deviceKey.thumbprint
  ) {
    return;
  }
  if (!inFlightRegistration) {
    inFlightRegistration = register(integrityEndpoint, deviceKey).finally(
      () => {
        inFlightRegistration = null;
      },
    );
  }
  await inFlightRegistration;
}

let backgroundRegistration: Promise<void> | null = null;

export function registerDeviceInBackground(
  configuredEndpoint: string | undefined = DEVICE_INTEGRITY_ENDPOINT,
): Promise<void> {
  const integrityEndpoint = deviceIntegrityEndpoint(configuredEndpoint);
  if (
    !backgroundRegistration &&
    integrityEndpoint &&
    isDeviceIntegritySupported()
  ) {
    backgroundRegistration = ensureRegistered(integrityEndpoint).catch(
      registrationError =>
        console.warn(
          'Background device registration failed:',
          registrationError,
        ),
    );
  }
  return backgroundRegistration ?? Promise.resolve();
}

/**
 * Forgets that the device integrity endpoint knows the device key, e.g. after it answers device_not_registered.
 */
export async function forgetRegistration(): Promise<void> {
  await NativeModules.RNSecureKeystoreModule.storeData(REGISTRATION_KEY, '');
}

export async function buildDeviceProof(
  integrityEndpoint: string,
  tokenEndpoint: string,
  formBody: string,
): Promise<string> {
  const deviceKey = await loadDeviceKey();
  const serverNonce = await fetchNonce(integrityEndpoint);
  const issuedAtSeconds = Math.floor(Date.now() / 1000);
  const proofHeader = {
    alg: 'ES256',
    typ: PROOF_TYPE,
    kid: deviceKey.thumbprint,
  };
  const proofClaims = {
    nonce: serverNonce,
    htm: 'POST',
    htu: tokenEndpoint.split(/[?#]/)[0],
    iat: issuedAtSeconds,
    exp: issuedAtSeconds + PROOF_LIFETIME_SECONDS,
    req_hash: base64url(Buffer.from(sha256(formBody))),
  };
  const signingInput = `${base64url(JSON.stringify(proofHeader))}.${base64url(
    JSON.stringify(proofClaims),
  )}`;
  const signature = await createSignatureECR1(
    '',
    Buffer.from(signingInput, 'utf8'),
    DEVICE_KEY_ALIAS,
  );
  return `${signingInput}.${signature}`;
}
