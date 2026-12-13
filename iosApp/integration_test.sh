#!/usr/bin/env bash
# Copyright 2026 The terCAD team. All rights reserved.
# Use of this source code is governed by a CC BY-NC-ND 4.0 license that can be found in the LICENSE file.
#
# Integration tests on a booted iOS simulator, then a smoke test of the real app (macOS with Xcode):
#
#   bash iosApp/integration_test.sh <simulator UDID> [output directory]
#
# 1. AppIntegrationTest (and the common unit tests) in the simulator: ./gradlew :shared:iosSimulatorArm64Test
# 2. The app is built for the simulator (unsigned), installed, launched and has to keep running.
#
# The output directory (default: $RUNNER_TEMP or build/integration) gets the logs and a screenshot.

set -uo pipefail

SIMULATOR=${1:?"Usage: $0 <simulator UDID> [output directory]"}
OUTPUT=${2:-${RUNNER_TEMP:-build/integration}}
BUNDLE_ID=com.tercad.zwyka
DERIVED_DATA=build/ios/simulator
mkdir -p "$OUTPUT"

echo "::group::Integration tests"
./gradlew :shared:iosSimulatorArm64Test -PiosSimulator="$SIMULATOR" --console=plain 2>&1 \
  | tee "$OUTPUT/zwyka_ios_integration.log"
status=${PIPESTATUS[0]}
echo "::endgroup::"
[ "$status" -eq 0 ] || echo "::error::iOS integration tests failed, see the iosSimulatorArm64Test report"

echo "::group::Build of the app for the simulator"
xcodebuild build \
  -project iosApp/module.xcodeproj \
  -scheme app \
  -configuration Debug \
  -destination "id=$SIMULATOR" \
  -derivedDataPath "$DERIVED_DATA" \
  CODE_SIGNING_ALLOWED=NO \
  > "$OUTPUT/zwyka_ios_build.log" 2>&1
build_status=$?
grep -E "error:|\*\* BUILD" "$OUTPUT/zwyka_ios_build.log" | tail -40
echo "::endgroup::"

APP=$(find "$DERIVED_DATA/Build/Products" -maxdepth 2 -name "Zwyka.app" -type d | head -1)
if [ "$build_status" -ne 0 ] || [ -z "$APP" ]; then
  echo "::error::The app was not built for the simulator, see zwyka_ios_build.log"
  exit 1
fi

echo "::group::Smoke test of the app"
xcrun simctl uninstall "$SIMULATOR" "$BUNDLE_ID" >/dev/null 2>&1 || true
xcrun simctl install "$SIMULATOR" "$APP"
xcrun simctl spawn "$SIMULATOR" log stream --style compact --predicate 'process == "Zwyka"' \
  > "$OUTPUT/zwyka_ios_console.log" 2>&1 &
LOG_PID=$!
trap 'kill "$LOG_PID" 2>/dev/null || true' EXIT

xcrun simctl launch "$SIMULATOR" "$BUNDLE_ID" | tee "$OUTPUT/zwyka_ios_launch.log"
# The welcome page of the first run, after the database is created.
sleep 15
xcrun simctl io "$SIMULATOR" screenshot --display=1 "$OUTPUT/zwyka_ios_smoke.png" || true
if xcrun simctl spawn "$SIMULATOR" launchctl list | grep -q "UIKitApplication:$BUNDLE_ID"; then
  echo "The app is running"
else
  echo "::error::The app is not running 15 s after its launch"
  mkdir -p "$OUTPUT/zwyka_ios_crash_reports"
  find ~/Library/Logs/DiagnosticReports -name "Zwyka*" -mmin -30 -exec cp {} "$OUTPUT/zwyka_ios_crash_reports/" \; 2>/dev/null || true
  status=1
fi
echo "::endgroup::"

exit "$status"
