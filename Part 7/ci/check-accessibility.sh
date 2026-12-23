#!/usr/bin/env bash
# This test only runs in a new, disposable, offline AVD on a GitHub-hosted runner.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" = true && "${RUNNER_ENVIRONMENT:-}" = github-hosted ]]
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_AVD_HOME="$RUNNER_TEMP/jarvis-avds"
mkdir -p "$ANDROID_AVD_HOME"
image='system-images;android-36;google_apis;x86_64'
sdkmanager "emulator" "$image"
echo no | avdmanager create avd -n jarvisSmoke -k "$image"
sudo chmod 666 /dev/kvm
emulator -avd jarvisSmoke -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -port 5560 > "$RUNNER_TEMP/emulator.log" 2>&1 &
pid=$!
trap 'kill "$pid" || true' EXIT
export ANDROID_SERIAL=emulator-5560
timeout 150 adb wait-for-device || { tail -40 "$RUNNER_TEMP/emulator.log"; exit 1; }
for i in {1..100}; do
  [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]] && break
  sleep 2
done
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ]]
adb shell input keyevent 82
adb install app/build/outputs/apk/debug/app-debug.apk
# Bundled OCR runs against synthetic text only, before enabling Accessibility.
bash gradlew --no-daemon --max-workers=3 :app:assembleDebugAndroidTest
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 160 adb shell am instrument -w -e class com.jarvis.assistant.vision.ImageReadTest \
    com.jarvis.assistant.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/ocr-result"
grep -F 'OK (4 tests)' "$RUNNER_TEMP/ocr-result"
echo "PASS English and Hindi OCR, changed labels and private input fixtures"

timeout 80 adb shell am instrument -w -e class com.jarvis.assistant.data.preferences.ChatDraftPersistenceTest \
    com.jarvis.assistant.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/chat-draft-result"
grep -F 'OK (2 tests)' "$RUNNER_TEMP/chat-draft-result"
echo "PASS encrypted multilingual chat draft persistence and clearing"

timeout 80 adb shell am instrument -w -e class com.jarvis.assistant.data.repository.ChatHistoryDeletePersistenceTest \
    com.jarvis.assistant.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/chat-delete-result"
grep -F 'OK (1 test)' "$RUNNER_TEMP/chat-delete-result"
echo "PASS selected chat turn deletion persistence"

pkg=com.jarvis.assistant
service="$pkg/.automation.accessibility.JarvisAccessibilityService"
adb shell am start -W -n "$pkg/.ui.home.MainActivity"
adb shell input keyevent KEYCODE_HOME
adb logcat -c
expect_log() {
  for i in {1..25}; do
    if adb logcat -d -s JarvisAccessibility:I | grep -F "$1"; then return 0; fi
    sleep 1
  done
  adb logcat -d -s AndroidRuntime:E ActivityManager:W JarvisAccessibility:I | tail -80
  adb shell dumpsys accessibility | grep -i jarvis || true
  exit 1
}
# Fixture has no accounts, credentials or permissions. Never change end-user settings.
for cycle in 1 2; do
  adb logcat -c
  bind_started=$(date +%s%3N)
  adb shell settings put secure enabled_accessibility_services "$service"
  expect_log 'JarvisAccessibilityService connected and active'
  echo "Bind cycle $cycle observed after $(( $(date +%s%3N) - bind_started )) ms including ADB polling"
  before="$(adb shell pidof "$pkg")"
  test -n "$before"
  adb shell dumpsys meminfo "$pkg" | grep -E "TOTAL PSS|TOTAL RSS" | head -2 || true
  if [[ "$cycle" = 2 ]]; then
    adb shell input keyevent KEYCODE_SLEEP
    # Watch for silent process replacement while the screen is off.
    for checkpoint in 1 2 3 4 5 6; do
      sleep 10
      test "$before" = "$(adb shell pidof "$pkg")"
      adb shell settings get secure enabled_accessibility_services | grep -Fq "$pkg"
    done
    echo "PASS six background checks over 60 seconds"
    adb shell input keyevent KEYCODE_WAKEUP
    adb shell wm dismiss-keyguard
    sleep 2
  else
    sleep 15
  fi
  test "$before" = "$(adb shell pidof "$pkg")"
  adb shell settings get secure enabled_accessibility_services | grep -F "$pkg"
  adb shell dumpsys activity services "$pkg" > "$RUNNER_TEMP/services"
  grep 'ServiceRecord.*JarvisAccessibilityService' "$RUNNER_TEMP/services"
  if grep 'ServiceRecord.*JarvisConversationService' "$RUNNER_TEMP/services"; then exit 1; fi
  if [[ "$cycle" = 2 ]]; then
    adb shell am start -W -n "$pkg/.ui.home.MainActivity"
    python3 ci/check-local-chat.py
    adb shell dumpsys activity services "$pkg" > "$RUNNER_TEMP/after-chat"
    grep 'ServiceRecord.*JarvisAccessibilityService' "$RUNNER_TEMP/after-chat"
    if grep 'ServiceRecord.*JarvisConversationService' "$RUNNER_TEMP/after-chat"; then exit 1; fi
  fi
  adb shell settings delete secure enabled_accessibility_services
  expect_log 'Accessibility disconnected'
  if [[ "$cycle" = 2 ]]; then
    for retry in {1..10}; do
      adb shell run-as "$pkg" cat shared_prefs/accessibility_health.xml > "$RUNNER_TEMP/events.xml"
      if python3 - "$RUNNER_TEMP/events.xml" <<'PY'
import sys
from xml.etree import ElementTree
values = {e.get("name"): int(e.get("value")) for e in ElementTree.parse(sys.argv[1]).findall("long")}
sys.exit(0 if values.get("unbound", 0) >= values.get("bound", 0) > 0 else 1)
PY
      then
        echo "PASS connection and disconnect timestamps"
        break
      fi
      if [[ "$retry" = 10 ]]; then exit 1; fi
      sleep 1
    done
  fi
  echo "Cycle $cycle: binding stable without automatic microphone startup and disconnect observed"
done

# The emulator must retain its own selection across a real reboot, with no
# additional settings writes between shutdown and the reconnection assertion.
[[ "$ANDROID_SERIAL" = emulator-5560 && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ]]
adb logcat -c
adb shell settings put secure enabled_accessibility_services "$service"
expect_log 'JarvisAccessibilityService connected and active'
old_boot="$(adb shell cat /proc/sys/kernel/random/boot_id | tr -d '\r')"
test -n "$old_boot"
adb shell sync
adb -s emulator-5560 reboot
ready=false
for _ in {1..120}; do
  sleep 2
  boot="$(timeout 5 adb shell cat /proc/sys/kernel/random/boot_id 2>/dev/null | tr -d '\r' || true)"
  [[ -n "$boot" && "$boot" != "$old_boot" ]] || continue
  if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]]; then
    ready=true
    break
  fi
done
[[ "$ready" = true ]]
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings get secure enabled_accessibility_services | grep -F "$pkg"
expect_log 'JarvisAccessibilityService connected and active'
adb shell am start -W -n "$pkg/.ui.home.MainActivity"
python3 ci/check-local-chat.py --after-reboot
adb shell dumpsys activity services "$pkg" > "$RUNNER_TEMP/after-reboot"
grep 'ServiceRecord.*JarvisAccessibilityService' "$RUNNER_TEMP/after-reboot"
if grep 'ServiceRecord.*JarvisConversationService' "$RUNNER_TEMP/after-reboot"; then exit 1; fi
adb shell settings delete secure enabled_accessibility_services
expect_log 'Accessibility disconnected'
echo "PASS Android 16 reboot, automatic system rebind and no voice service"
