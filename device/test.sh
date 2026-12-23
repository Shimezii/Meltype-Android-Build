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
adb shell svc wifi disable
adb shell svc data disable
python3 device/smoke.py core
adb exec-out run-as "$pkg" cat no_backup/lab_prediction.v1 > "$RUNNER_TEMP/prediction.bin"
python3 - "$RUNNER_TEMP/prediction.bin" <<'PY'
import sys
b=open(sys.argv[1],"rb").read()
assert len(b)>28 and b"software" not in b
print("Encrypted model persisted")
PY

# Test Japanese vowel remapping separately without changing the standard smoke tests.
adb shell am force-stop lab.editor
adb shell am force-stop "$pkg"
echo '<map><int name="vowelLayout" value="2" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
adb logcat -c
python3 device/smoke.py --layout-only
