#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

if [[ -z "${JAVA_HOME:-}" && -d "/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home" ]]; then
  export JAVA_HOME="/Library/Java/JavaVirtualMachines/amazon-corretto-21.jdk/Contents/Home"
fi

./gradlew assembleDebug

APK_PATH="$ROOT_DIR/app/build/outputs/apk/debug/app-debug.apk"
if [[ ! -f "$APK_PATH" ]]; then
  echo "APK not found: $APK_PATH" >&2
  exit 1
fi

echo "Installing APK via adb..."
adb install -r "$APK_PATH"

echo "Granting background clipboard detection permission via adb..."
adb shell pm grant dev.kotodana.android android.permission.READ_LOGS
adb shell appops set dev.kotodana.android READ_CLIPBOARD allow || true

echo "Done! Open Kotodana on your device and enable the Overlay permission and the Kotodana keyboard in the Settings tab."
