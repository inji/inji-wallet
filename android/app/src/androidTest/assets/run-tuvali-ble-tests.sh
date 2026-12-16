#!/bin/bash
# Runs the Tuvali verifier test on one device, reads the advertised URI from its logcat,
# then runs the Tuvali wallet test on the other device with that URI as openIdUri.
#
# Usage: run-tuvali-ble-tests.sh <verifier_ip:port> <wallet_ip:port> [app_id]
# Example: run-tuvali-ble-tests.sh 100.124.30.200:5555 100.124.30.201:5555

set -u

if [ "$#" -lt 2 ]; then
  echo "Usage: $0 <verifier_ip:port> <wallet_ip:port> [app_id]"
  exit 2
fi

VERIFIER_DEVICE="$1"
WALLET_DEVICE="$2"
APP_ID="${3:-io.mosip.residentapp}"

RUNNER="$APP_ID.test/io.mosip.residentapp.sdkcontract.testrunner.InstrumentationRunner"
VERIFIER_TEST="io.mosip.residentapp.sdkcontract.tests.ble.TuvaliVerifierInstrumentedTest#advertise_waitReceive_sendStatuses"
WALLET_TEST="io.mosip.residentapp.sdkcontract.tests.ble.TuvaliWalletInstrumentedTest#connect_send_receiveStatuses"
URI_WAIT_SECONDS=120

VERIFIER_OUT="$(mktemp)"
WALLET_OUT="$(mktemp)"
trap 'rm -f "$VERIFIER_OUT" "$WALLET_OUT"' EXIT

adb connect "$VERIFIER_DEVICE" >/dev/null
adb connect "$WALLET_DEVICE" >/dev/null

PERMISSIONS="android.permission.BLUETOOTH_CONNECT android.permission.BLUETOOTH_SCAN android.permission.BLUETOOTH_ADVERTISE"
LOCATION_PERMISSION="android.permission.ACCESS_FINE_LOCATION"

# Grants run on both packages; a grant is skipped quietly if the package does not declare it
# (for example BLUETOOTH_* on Android 11 and below).
grant_permissions() {
  local device="$1"
  local sdk_version
  sdk_version="$(adb -s "$device" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')"

  for package in "$APP_ID" "$APP_ID.test"; do
    for permission in $PERMISSIONS; do
      adb -s "$device" shell pm grant "$package" "$permission" >/dev/null 2>&1
    done
    if [ -n "$sdk_version" ] && [ "$sdk_version" -le 30 ]; then
      adb -s "$device" shell pm grant "$package" "$LOCATION_PERMISSION" >/dev/null 2>&1
    fi
  done
}

grant_permissions "$VERIFIER_DEVICE"
grant_permissions "$WALLET_DEVICE"

adb -s "$VERIFIER_DEVICE" logcat -c

echo "Starting verifier test on $VERIFIER_DEVICE"
adb -s "$VERIFIER_DEVICE" shell am instrument -w -e class "$VERIFIER_TEST" "$RUNNER" >"$VERIFIER_OUT" 2>&1 &
VERIFIER_PID=$!

OPENID_URI=""
for _ in $(seq 1 "$URI_WAIT_SECONDS"); do
  OPENID_URI="$(adb -s "$VERIFIER_DEVICE" logcat -d -v raw -s TuvaliVerifierIT:I \
    | tr -d '\r' | grep -o 'TUVALI_URI=.*' | tail -n 1 | cut -d= -f2-)"
  [ -n "$OPENID_URI" ] && break
  sleep 1
done

if [ -z "$OPENID_URI" ]; then
  echo "Could not read TUVALI_URI from the verifier logs. Verifier output:"
  cat "$VERIFIER_OUT"
  kill "$VERIFIER_PID" 2>/dev/null
  exit 1
fi
echo "openIdUri: $OPENID_URI"

# The URI has '&', so it is single-quoted for the shell on the device.
echo "Starting wallet test on $WALLET_DEVICE"
adb -s "$WALLET_DEVICE" shell "am instrument -w -e class $WALLET_TEST -e openIdUri '$OPENID_URI' $RUNNER" >"$WALLET_OUT" 2>&1

wait "$VERIFIER_PID"

echo "----- verifier -----"
cat "$VERIFIER_OUT"
echo "----- wallet -----"
cat "$WALLET_OUT"

# am instrument exits 0 even when a test fails, so check the result line instead.
if grep -q '^OK (' "$VERIFIER_OUT" && grep -q '^OK (' "$WALLET_OUT"; then
  echo "PASSED: verifier and wallet tests"
  exit 0
fi

echo "FAILED: see output above"
exit 1
