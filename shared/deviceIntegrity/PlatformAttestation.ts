import {NativeModules} from 'react-native';
import {PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER} from 'react-native-dotenv';
import {isIOS} from '../constants';

export type PlatformAttestation = {
  platform: 'ANDROID' | 'IOS';
  integrityToken: string;
};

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

async function withAttestationRetry<T>(
  requestAttestation: () => Promise<T>,
): Promise<T> {
  for (let retriesDone = 0; ; retriesDone++) {
    try {
      return await requestAttestation();
    } catch (attestationError) {
      const errorCode = String(
        (attestationError as {code?: unknown})?.code ?? '',
      );
      if (
        !RETRYABLE_ATTESTATION_ERRORS.has(errorCode) ||
        retriesDone >= ATTESTATION_RETRY_DELAYS_MS.length
      ) {
        throw attestationError;
      }
      await new Promise(resolve =>
        setTimeout(resolve, ATTESTATION_RETRY_DELAYS_MS[retriesDone]),
      );
    }
  }
}

export async function attestDevice(
  attestationChallenge: string,
): Promise<PlatformAttestation> {
  if (isIOS()) {
    const {attestation} = await withAttestationRetry(() =>
      NativeModules.RNAppAttestModule.attest(attestationChallenge),
    );
    return {platform: 'IOS', integrityToken: attestation};
  }
  const integrityToken = await withAttestationRetry(() =>
    NativeModules.RNPlayIntegrityModule.requestIntegrityToken(
      attestationChallenge,
      PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER ?? '',
    ),
  );
  return {platform: 'ANDROID', integrityToken};
}

// Apple: a key whose attestation is rejected should not be reused, so the next attempt creates a new one
export async function discardRejectedAttestation(): Promise<void> {
  if (isIOS()) {
    await NativeModules.RNAppAttestModule.resetKey();
  }
}
