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
# Debug builds also write the chat screen's counters to a file from a background thread (ChatDebug in the app), so
# the file is current even while the main thread is stuck. It is copied before and after the sample: the two copies
# show what is still counting up.
LOG="${RUNNER_TEMP:-/tmp}/ios-ui.log"
HANGS="${RUNNER_TEMP:-/tmp}/ios-hangs"
rm -rf "$HANGS" "$LOG"; mkdir -p "$HANGS"; : > "$LOG"
copy_counters() {
  newest=$(ls -t "$HOME/Library/Developer/CoreSimulator/Devices/$UDID"/data/Containers/Data/Application/*/tmp/chat-debug-counters.txt 2>/dev/null | head -1 || true)
  if [ -n "$newest" ]; then cp "$newest" "$1" || true; fi
  return 0
}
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
    copy_counters "$HANGS/hang-$taken.counters-before.txt"
    sample "$pid" 3 -file "$HANGS/hang-$taken.txt" >/dev/null 2>&1
    copy_counters "$HANGS/hang-$taken.counters-after.txt"
  done
) &
WATCH=$!
show_hangs() {
  kill "$WATCH" 2>/dev/null || true
  wait "$WATCH" 2>/dev/null || true
  for f in "$HANGS"/hang-[0-9]*.txt; do
    [ -f "$f" ] || continue
    echo "=== The app did not settle. Sample $f ==="
    for c in "${f%.txt}.counters-before.txt" "${f%.txt}.counters-after.txt"; do
      [ -f "$c" ] || continue
      echo "--- Chat counters and traces, $(basename "$c")"
      sed -n '1,90p' "$c" | cut -c1-400
    done
    echo "--- The app's own frames on any thread, most samples first"
    grep -E "\(in (App|App\.debug\.dylib|AppCore|Messaging|LocalStore)\)" "$f" \
      | sed -E 's/^[ +!:|]*[0-9]+ //; s/ +\+ [0-9]+ +\[0x[0-9a-f]+\]//' | sort | uniq -c | sort -rn | sed -n '1,60p' | cut -c1-260
    echo "--- Busiest frames"
    sed -n '/^Sort by top of stack/,/^$/p' "$f" | sed -n '1,25p' | cut -c1-200
    echo "--- Main thread, first 60 frames"
    sed -n '/^Call graph:/,$p' "$f" | sed -n '1,60p' | cut -c1-200
    # The first 60 frames end inside one branch. This lists every branch of the main thread that has at least a
    # twentieth of its samples, as "depth samples frame", so the other things the loop runs can be seen.
    echo "--- Main thread, branches with 5% of the samples or more"
    sed -n '/^Call graph:/,$p' "$f" | awk '
      /^    [0-9]+ Thread_/ { threads++; if (threads == 1) total = $1 }
      threads == 1 {
        line = $0
        match(line, /^[ +!:|]*/)
        depth = int(RLENGTH / 2)
        line = substr(line, RLENGTH + 1)
        count = line + 0
        if (count * 20 >= total) {
          sub(/^[0-9]+ /, "", line)
          sub(/ +\[0x[0-9a-fx,.]+\].*$/, "", line)
          sub(/ \+ [0-9,.]+$/, "", line)
          print depth, count, line
        }
      }' | sed -n '1,260p' | cut -c1-190
  done
}
trap show_hangs EXIT

xcodebuild -project App.xcodeproj -scheme AppiOS -destination "id=$UDID" \
  -configuration Debug -resultBundlePath "$RESULT" CODE_SIGNING_ALLOWED=NO test 2>&1 | tee "$LOG"

# The notification service extension must be embedded and declare the right extension point.
. "$HERE/lib-nse.sh"
check_nse AppiOS "id=$UDID" "PlugIns/*.appex/Info.plist"
check_app_ids AppiOS "id=$UDID" "Info.plist" "" "PlugIns/*.appex/Info.plist" .nse
