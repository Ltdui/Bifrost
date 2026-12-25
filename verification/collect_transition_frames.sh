#!/usr/bin/env bash
# Host-side convenience only; requires a connected Android test device.
set -eu
package="${1:-com.aistra.hail.freezehold.stable72}"
case "$package" in com.aistra.hail.freezehold.performance69|com.aistra.hail.freezehold.motion70|com.aistra.hail.freezehold.stable71|com.aistra.hail.freezehold.stable72) ;; *) echo "Provide a known v69/v70/v71/v72 test package"; exit 1;; esac
out="${2:-motion-frames-$package-$(date +%Y%m%d-%H%M%S)}"
mkdir -p "$out"
adb shell dumpsys gfxinfo "$package" reset >/dev/null
echo "Use the specified tap/swipe journey, then press ENTER here."
read -r _
adb shell dumpsys gfxinfo "$package" framestats > "$out/framestats.txt"
adb shell dumpsys meminfo "$package" > "$out/meminfo.txt"
printf 'Saved device frame and memory metrics in %s\n' "$out"
