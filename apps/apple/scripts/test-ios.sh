#!/bin/bash
# Generates the Xcode project and runs the iPhone UI tests on an available simulator.
# IOS_RUNTIME=17 (or 18) picks a simulator with that iOS version when one is installed.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
cd "$HERE/.."

# The app links CallMedia, whose RNNoise model weights are not committed.
Packages/CallMedia/scripts/fetch-rnnoise-model.sh

xcodegen generate --spec project.yml

UDID=$(xcrun simctl list devices available -j | IOS_RUNTIME="${IOS_RUNTIME:-}" python3 -c '
import json, os, sys
want = os.environ["IOS_RUNTIME"]
devs = json.load(sys.stdin)["devices"]
runtimes = sorted((rt for rt in devs if "iOS" in rt), reverse=True)
if want:
    runtimes = [rt for rt in runtimes if ("iOS-" + want + "-") in rt]
print(next(d["udid"] for rt in runtimes for d in devs[rt] if d["name"].startswith("iPhone")))')

# Boot and wait first: XCTest against a still-booting simulator fails to initialize UI testing.
xcrun simctl boot "$UDID" || true
xcrun simctl bootstatus "$UDID" -b

RESULT="${RUNNER_TEMP:-/tmp}/ios-ui.xcresult"
rm -rf "$RESULT"

# Hang watch. A frozen app otherwise shows up only as a UI test that timed out. Each time XCTest reports that the
# app did not settle, this takes a sample of the app, and the main thread's stack is printed when the script ends.
LOG="${RUNNER_TEMP:-/tmp}/ios-ui.log"
HANGS="${RUNNER_TEMP:-/tmp}/ios-hangs"
rm -rf "$HANGS" "$LOG"; mkdir -p "$HANGS"; : > "$LOG"
(
  set +e
  seen=0; taken=0
  while sleep 5; do
    n=$(grep -c "idle notification not received" "$LOG" 2>/dev/null)
    [ "${n:-0}" -gt "$seen" ] || continue
    seen=$n
    [ "$taken" -lt 4 ] || continue
    pid=$(pgrep -f "Devices/$UDID/.*/App\.app/App" | head -1)
    [ -n "$pid" ] || continue
    taken=$((taken + 1))
    sample "$pid" 3 -file "$HANGS/hang-$taken.txt" >/dev/null 2>&1
  done
) &
WATCH=$!
show_hangs() {
  kill "$WATCH" 2>/dev/null || true
  for f in "$HANGS"/hang-*.txt; do
    [ -f "$f" ] || continue
    echo "=== The app did not settle. Sample $f: busiest frames, then the call graph ==="
    awk '/^Sort by top of stack/{on=1} on{print} on&&/^$/{exit}' "$f" | head -30 | cut -c1-240
    awk '/^Call graph:/{on=1} on{print}' "$f" | head -160 | cut -c1-240
  done
}
trap show_hangs EXIT

xcodebuild -project App.xcodeproj -scheme AppiOS -destination "id=$UDID" \
  -configuration Debug -resultBundlePath "$RESULT" CODE_SIGNING_ALLOWED=NO test 2>&1 | tee "$LOG"

# The notification service extension must be embedded and declare the right extension point.
. "$HERE/lib-nse.sh"
check_nse AppiOS "id=$UDID" "PlugIns/*.appex/Info.plist"
check_app_ids AppiOS "id=$UDID" "Info.plist" "" "PlugIns/*.appex/Info.plist" .nse
