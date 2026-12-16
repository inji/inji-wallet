# Android Instrumentation Tests

## 1) Local setup

1. Start from repo root and create/update `.env` (same level as `android/`).
2. Ensure device(s) are visible in ADB (`adb devices`).
3. Build/install test APKs once:

```bash
cd android
./gradlew :app:installResidentappDebug :app:installResidentappDebugAndroidTest
```

> On Windows, use `gradlew.bat` instead of `./gradlew`.

## 2) `.env` values used by androidTest

`android/app/build.gradle` auto-maps **all** uppercase underscore keys from `.env` into instrumentation args (snake_case -> lowerCamelCase).
Example: `TRUSTED_VERIFIERS` -> `trustedVerifiers`.

Required by current sdkcontract tests:

```env
MIMOTO_HOST=
VERIFY_HOST=
TRUSTED_VERIFIERS=   # use raw URL content endpoint, not github.com/.../blob/...

MOCK_INDIVIDUAL_ID=
MOCK_OTP=
MDOC_INDIVIDUAL_ID=
SUNBIRD_POLICY_NAME=
SUNBIRD_POLICY_NUMBER=
SUNBIRD_DOB=

STAY_PROTECTED_ISSUER_ID=
STAY_PROTECTED_CREDENTIAL_CONFIGURATION_ID=
MOCK_ISSUER_ID=
MOCK_CREDENTIAL_CONFIGURATION_ID=
MDOC_ISSUER_ID=
MDOC_CREDENTIAL_CONFIGURATION_ID=
```

## 3) Gradle / runner configuration

- Runner: `io.mosip.residentapp.sdkcontract.testrunner.InstrumentationRunner`
- Suite definitions: `android/app/src/androidTest/assets/instrumentation-test-suites.xml`
- Default flavor suite list is set in `android/app/build.gradle` under:
  `productFlavors.residentapp.testInstrumentationRunnerArguments["suite"]`

Run all configured suites:

```bash
cd android
./gradlew :app:connectedResidentappDebugAndroidTest
```

Run a specific suite:

```bash
adb -s <device-ip:port> shell am instrument -w \
  -e suite sunbirdFlowSuite \
  io.mosip.residentapp.test/io.mosip.residentapp.sdkcontract.testrunner.InstrumentationRunner
```

Run a specific class:

```bash
adb -s <device-ip:port> shell am instrument -w \
  -e class io.mosip.residentapp.sdkcontract.tests.MockCredentialDownloadInstrumentedTest \
  io.mosip.residentapp.test/io.mosip.residentapp.sdkcontract.testrunner.InstrumentationRunner
```

## 4) BLE flow (2 devices over IP)

Script: `android/app/src/androidTest/assets/run-tuvali-ble-tests.sh`
It runs verifier on device A, reads `TUVALI_URI` from logs, then runs wallet on device B with `openIdUri`.

Usage:

```bash
cd android/app/src/androidTest/assets
bash run-tuvali-ble-tests.sh <verifier-ip:port> <wallet-ip:port> [app_id]
```

Example:

```bash
bash run-tuvali-ble-tests.sh 100.124.30.200:5555 100.124.30.201:5555 io.mosip.residentapp
```

Notes:
- Keep Bluetooth ON on both devices.
- For non-default app ID/flavor, pass `[app_id]` so runner/package resolution is correct.
- Script grants BLE permissions for `<app_id>` and `<app_id>.test` before running tests.
