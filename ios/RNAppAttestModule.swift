import Foundation
import DeviceCheck
import CryptoKit
import React

/**
 * Bridges Apple's App Attest service (DCAppAttestService) to React Native so mimoto can verify
 * that a device key is registered from a genuine, unmodified instance of Inji Wallet.
 *
 * iOS counterpart of RNPlayIntegrityModule on Android.
 * See https://developer.apple.com/documentation/devicecheck/establishing-your-app-s-integrity
 */
@objc(RNAppAttestModule)
class RNAppAttestModule: NSObject, RCTBridgeModule {

  // UserDefaults is cleared on reinstall, matching the App Attest key's own lifecycle
  // (keys survive app updates but not reinstall, device migration or backup restore).
  private static let keyIdStorageKey = "inji.appAttest.keyId"

  static func moduleName() -> String! {
    return "RNAppAttestModule"
  }

  @objc
  static func requiresMainQueueSetup() -> Bool {
    return false
  }

  private var service: DCAppAttestService {
    return DCAppAttestService.shared
  }

  /// Not every device supports App Attest (e.g. the simulator); callers must bypass gracefully.
  @objc
  func isSupported(_ resolve: @escaping RCTPromiseResolveBlock,
                   reject: @escaping RCTPromiseRejectBlock) {
    resolve(service.isSupported)
  }

  /// Creates a new Secure Enclave key and returns its keyId. The keyId cannot be retrieved later.
  @objc
  func generateKey(_ resolve: @escaping RCTPromiseResolveBlock,
                   reject: @escaping RCTPromiseRejectBlock) {
    guard service.isSupported else {
      return reject("FEATURE_UNSUPPORTED", "App Attest is not supported on this device", nil)
    }
    service.generateKey { keyId, error in
      if let error = error {
        return self.rejectWith(error, reject)
      }
      guard let keyId = keyId else {
        return reject("APP_ATTEST_ERROR", "App Attest returned no key identifier", nil)
      }
      resolve(keyId)
    }
  }

  /**
   * Asks Apple to attest the key. clientDataHash = SHA-256(UTF-8(challenge)), as the server expects.
   * @param challenge the one-time value from the server (for Inji: the integrity nonce)
   * @return base64-encoded CBOR attestation object
   */
  @objc
  func attestKey(_ keyId: String,
                 challenge: String,
                 resolve: @escaping RCTPromiseResolveBlock,
                 reject: @escaping RCTPromiseRejectBlock) {
    let clientDataHash = Data(SHA256.hash(data: Data(challenge.utf8)))
    service.attestKey(keyId, clientDataHash: clientDataHash) { attestation, error in
      if let error = error {
        return self.rejectWith(error, reject)
      }
      guard let attestation = attestation else {
        return reject("APP_ATTEST_ERROR", "App Attest returned no attestation", nil)
      }
      resolve(attestation.base64EncodedString())
    }
  }

  /**
   * Convenience used for registration: reuses the stored keyId or creates one, attests it, and
   * applies Apple's retry rule: on serverUnavailable keep the key and retry later with it;
   * on any other error discard the keyId so the next attempt starts with a new key.
   * @return { keyId, attestation } with attestation base64-encoded
   */
  @objc
  func attest(_ challenge: String,
              resolve: @escaping RCTPromiseResolveBlock,
              reject: @escaping RCTPromiseRejectBlock) {
    guard service.isSupported else {
      return reject("FEATURE_UNSUPPORTED", "App Attest is not supported on this device", nil)
    }
    let attestWith: (String) -> Void = { keyId in
      let clientDataHash = Data(SHA256.hash(data: Data(challenge.utf8)))
      self.service.attestKey(keyId, clientDataHash: clientDataHash) { attestation, error in
        if let error = error {
          if (error as? DCError)?.code != .serverUnavailable {
            UserDefaults.standard.removeObject(forKey: RNAppAttestModule.keyIdStorageKey)
          }
          return self.rejectWith(error, reject)
        }
        guard let attestation = attestation else {
          return reject("APP_ATTEST_ERROR", "App Attest returned no attestation", nil)
        }
        resolve(["keyId": keyId, "attestation": attestation.base64EncodedString()])
      }
    }

    if let storedKeyId = UserDefaults.standard.string(forKey: RNAppAttestModule.keyIdStorageKey) {
      return attestWith(storedKeyId)
    }
    service.generateKey { keyId, error in
      if let error = error {
        return self.rejectWith(error, reject)
      }
      guard let keyId = keyId else {
        return reject("APP_ATTEST_ERROR", "App Attest returned no key identifier", nil)
      }
      UserDefaults.standard.set(keyId, forKey: RNAppAttestModule.keyIdStorageKey)
      attestWith(keyId)
    }
  }

  /// Optional: signs request data with the attested key. clientDataHash = SHA-256(UTF-8(clientData)).
  @objc
  func generateAssertion(_ keyId: String,
                         clientData: String,
                         resolve: @escaping RCTPromiseResolveBlock,
                         reject: @escaping RCTPromiseRejectBlock) {
    let clientDataHash = Data(SHA256.hash(data: Data(clientData.utf8)))
    service.generateAssertion(keyId, clientDataHash: clientDataHash) { assertion, error in
      if let error = error {
        return self.rejectWith(error, reject)
      }
      guard let assertion = assertion else {
        return reject("APP_ATTEST_ERROR", "App Attest returned no assertion", nil)
      }
      resolve(assertion.base64EncodedString())
    }
  }

  /// Forgets the stored keyId, e.g. after mimoto rejects the attestation.
  @objc
  func resetKey(_ resolve: @escaping RCTPromiseResolveBlock,
                reject: @escaping RCTPromiseRejectBlock) {
    UserDefaults.standard.removeObject(forKey: RNAppAttestModule.keyIdStorageKey)
    resolve(true)
  }

  private func rejectWith(_ error: Error, _ reject: RCTPromiseRejectBlock) {
    let code: String
    switch (error as? DCError)?.code {
    case .some(.serverUnavailable): code = "SERVER_UNAVAILABLE"
    case .some(.invalidKey): code = "INVALID_KEY"
    case .some(.invalidInput): code = "INVALID_INPUT"
    case .some(.featureUnsupported): code = "FEATURE_UNSUPPORTED"
    case .some(.unknownSystemFailure): code = "UNKNOWN_SYSTEM_FAILURE"
    default: code = "APP_ATTEST_ERROR"
    }
    reject(code, error.localizedDescription, error)
  }
}
