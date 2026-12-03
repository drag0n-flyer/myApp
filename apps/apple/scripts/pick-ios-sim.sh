#!/bin/bash
# Sourced by the iOS test scripts. pick_ios_sim <xcodebuild args that select a scheme> prints the chosen UDID on stdout
# (details on stderr). One rule for every script: the simulator must be one xcodebuild accepts for the scheme.
# Runtime order: the iOS version of the iphonesimulator SDK first, then the newest older one, then the rest.
# IOS_RUNTIME=17 (or 18) limits the choice to that iOS version. If xcodebuild lists none of the candidates, a new
# iPhone is created on the SDK's runtime.

# Prints "udid runtime-key" lines, best first. Reads `simctl list devices available -j` on stdin; SDK and IOS_RUNTIME
# come from the environment.
ios_sim_candidates() {
  python3 -c '
import json, os, re, sys
want = os.environ.get("IOS_RUNTIME", "")
sdk = tuple(int(x) for x in (re.findall(r"\d+", os.environ.get("SDK", ""))[:2] + ["0", "0"])[:2])
devs = json.load(sys.stdin)["devices"]
def ver(rt):
    m = re.search(r"iOS-(\d+)(?:-(\d+))?", rt)
    return (int(m.group(1)), int(m.group(2) or 0)) if m else None
rts = [rt for rt in devs if ver(rt)]
if want:
    rts = [rt for rt in rts if ("iOS-" + want + "-") in rt or rt.endswith("iOS-" + want)]
rts.sort(key=ver, reverse=True)
if sdk != (0, 0):
    rts = [r for r in rts if ver(r) == sdk] + [r for r in rts if ver(r) < sdk] + [r for r in rts if ver(r) > sdk]
for rt in rts:
    for d in devs[rt]:
        if d["name"].startswith("iPhone"):
            print(d["udid"], rt)
'
}

pick_ios_sim() {
  local sdk dests udid rt rtid dtype
  sdk=$(xcrun --sdk iphonesimulator --show-sdk-version)
  dests=$(xcodebuild "$@" -showdestinations 2>&1 || true)
  while read -r udid rt; do
    [ -n "$udid" ] || continue
    if grep -q "id:$udid" <<<"$dests"; then
      echo "Simulator: $udid runtime $rt (iphonesimulator SDK $sdk)" >&2
      echo "$udid"; return 0
    fi
    echo "Simulator $udid ($rt) is not a destination of xcodebuild; trying the next" >&2
  done < <(xcrun simctl list devices available -j | SDK="$sdk" ios_sim_candidates)

  rtid=$(xcrun simctl list runtimes available -j | SDK="$sdk" python3 -c '
import json, os, re, sys
sdk = ".".join((re.findall(r"\d+", os.environ["SDK"]) + ["0"])[:2])
for r in json.load(sys.stdin)["runtimes"]:
    if r.get("platform", "iOS") == "iOS" and ".".join((re.findall(r"\d+", r["version"]) + ["0"])[:2]) == sdk:
        print(r["identifier"]); break')
  dtype=$(xcrun simctl list devicetypes -j | python3 -c '
import json, sys
print(next(t["identifier"] for t in json.load(sys.stdin)["devicetypes"] if t["name"].startswith("iPhone")))')
  [ -n "$rtid" ] || { echo "No iOS $sdk simulator runtime installed" >&2; return 1; }
  udid=$(xcrun simctl create "CI iPhone" "$dtype" "$rtid")
  echo "Simulator: created $udid ($dtype) on $rtid (iphonesimulator SDK $sdk)" >&2
  echo "$udid"
}
