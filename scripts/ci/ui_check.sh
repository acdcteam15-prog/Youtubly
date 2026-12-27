#!/usr/bin/env bash
# Opens the app on an emulator, walks through its screens in light and dark, Arabic and English, taps around at random and
# looks for crashes. Pictures go to ui-check/, a crash to ui-check/crash.txt. Used by .github/workflows/ui-check.yml.
set -u
PKG=com.youtubly.app
OUT=ui-check
APK=$(ls app/build/outputs/apk/debug/*.apk | head -1)
mkdir -p "$OUT"

adb install -r -g "$APK" || { echo "could not install"; exit 0; }
adb shell settings put global window_animation_scale 0
adb logcat -b crash -c

shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
open() { adb shell am start -W -a android.intent.action.VIEW -d "youtubly://$1" -n "$PKG/.AppActivity" > /dev/null; sleep "${2:-4}"; }
crashed() { adb logcat -b crash -d | grep -q "Process: $PKG"; }

# The look is kept in one small file, so any theme can be put on without tapping.
look() {   # theme, mode, language, pattern, gradients
  adb shell am force-stop "$PKG"
  local xml="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"theme\">$1</string><string name=\"appearance\">$2</string><string name=\"language\">$3</string><string name=\"pattern\">$4</string><boolean name=\"gradients\" value=\"$5\" /><boolean name=\"daily\" value=\"false\" /><boolean name=\"icon_follows\" value=\"true\" /></map>"
  printf '%s' "$xml" | adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs; cat > shared_prefs/look.xml'"
}

adb shell am start -W -n "$PKG/.AppActivity" > /dev/null; sleep 12; shot 00-first-start
N=1
for L in "booky light en none false" "midnight dark en stars true" "rose light ar lattice true" "black dark ar dots false"; do
  set -- $L
  look "$1" "$2" "$3" "$4" "$5"
  adb shell am start -W -n "$PKG/.AppActivity" > /dev/null; sleep 8
  shot "$(printf %02d $N)-$1-$2-$3-home"
  for S in search downloads playlists audio updates appearance; do open "$S"; shot "$(printf %02d $N)-$1-$2-$3-$S"; done
  crashed && break
  N=$((N + 1))
done

# Leaving the app switches the launcher icon and the splash screen; it must open again afterwards.
adb shell input keyevent KEYCODE_HOME; sleep 6
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1; sleep 6; shot 90-reopened
adb shell pidof "$PKG" > /dev/null || echo "The app did not open again after the icon changed" > "$OUT/crash.txt"

# Random taps, always the same ones, inside this app only.
adb shell monkey -p "$PKG" -s 20261227 --throttle 250 --pct-syskeys 0 --pct-appswitch 2 --kill-process-after-error 600 > "$OUT/monkey.txt" 2>&1
shot 99-after-taps

if crashed; then adb logcat -b crash -d | grep -v '^-' | head -80 > "$OUT/crash.txt"; fi
exit 0
