#!/usr/bin/env bash

# Copyright 2026 The terCAD team. All rights reserved.
# Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.

set -uo pipefail

PACKAGE=com.tercad.zwyka
OUTPUT=${1:-${RUNNER_TEMP:-build/integration}}
mkdir -p "$OUTPUT"

adb wait-for-device
adb logcat -c || true
adb logcat > "$OUTPUT/zwyka_android_logcat.log" 2>&1 &
LOGCAT_PID=$!
trap 'kill "$LOGCAT_PID" 2>/dev/null || true' EXIT

echo "::group::Integration tests"
./gradlew :shared:connectedAndroidDeviceTest --console=plain 2>&1 | tee "$OUTPUT/zwyka_android_integration.log"
status=${PIPESTATUS[0]}
echo "::endgroup::"
[ "$status" -eq 0 ] || echo "::error::Android integration tests failed, see the androidTests report"

echo "::group::Smoke test of the app"
./gradlew :androidApp:installDebug --console=plain 2>&1 | tee "$OUTPUT/zwyka_android_install.log"
install_status=${PIPESTATUS[0]}
if [ "$install_status" -ne 0 ]; then
  echo "::error::The debug build of the app was not installed"
  status=1
else
  adb shell pm clear "$PACKAGE" >/dev/null || true
  adb logcat -c -b crash || true
  adb shell am start -W -n "$PACKAGE/.MainActivity" | tee "$OUTPUT/zwyka_android_launch.log"
  # The welcome page of the first run, after the database is created.
  sleep 10
  adb exec-out screencap -p > "$OUTPUT/zwyka_android_smoke.png" || true
  adb logcat -d -b crash > "$OUTPUT/zwyka_android_crash.log" 2>&1 || true
  if ! adb shell pidof "$PACKAGE" >/dev/null; then
    echo "::error::The app is not running 10 s after its start"
    status=1
  elif grep -q "$PACKAGE" "$OUTPUT/zwyka_android_crash.log"; then
    echo "::error::The app has crashed, see zwyka_android_crash.log"
    status=1
  else
    echo "The app is running"
  fi
fi
echo "::endgroup::"

exit "$status"
