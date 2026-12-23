#!/usr/bin/env bash
set -eu
pkg=com.kazumaproject.markdownhelperkeyboard.shimezii.lab
adb shell run-as "$pkg" mkdir -p shared_prefs
echo '<map><boolean name="stats" value="true" /><boolean name="learn" value="true" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
python3 device/smoke.py
adb exec-out run-as "$pkg" cat shared_prefs/lab01.xml > "$RUNNER_TEMP/stats.xml"
python3 - "$RUNNER_TEMP/stats.xml" <<'PY'
import xml.etree.ElementTree as ET, sys
data={e.get("name"):int(e.get("value")) for e in ET.parse(sys.argv[1]).getroot() if e.tag=="int"}
print("aggregate stats", data)
assert data["strokes"] == 10 and data["deletes"] == 1
assert data["heats"] == 2 and data["heatd"] == 1
assert data["heata"] == 2 and data["heati"] == 2 and data["heatk"] == 1
assert data["k1a"] >= 1 and data["k1i"] >= 1
PY

adb shell am force-stop lab.editor
adb shell am force-stop "$pkg"
echo '<map><boolean name="core" value="true" /><boolean name="mel" value="false" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
adb logcat -c
python3 device/smoke.py core
