#!/usr/bin/env bash
set -eu
pkg=com.kazumaproject.markdownhelperkeyboard.shimezii.lab
adb shell run-as "$pkg" mkdir -p shared_prefs
echo '<map><boolean name="core" value="true" /><boolean name="personalRank" value="true" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
python3 device/smoke.py core
adb exec-out run-as "$pkg" cat shared_prefs/lab_rank.xml > "$RUNNER_TEMP/rank-before.xml"
python3 - "$RUNNER_TEMP/rank-before.xml" <<'PY'
import sys, re, xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
assert any(e.tag=='int' and re.fullmatch(r'h[0-9a-f]{64}',e.get('name','')) and int(e.get('value'))>=1 for e in root)
assert all(e.get('name')=='salt' or re.fullmatch(r'h[0-9a-f]{64}',e.get('name','')) for e in root)
print('Explicit selections recorded as bounded counters')
PY
adb shell am force-stop lab.editor
adb shell am force-stop "$pkg"
echo '<map><boolean name="core" value="true" /><boolean name="personalRank" value="false" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
adb logcat -c
python3 device/smoke.py core
adb exec-out run-as "$pkg" cat shared_prefs/lab_rank.xml > "$RUNNER_TEMP/rank-after.xml"
cmp "$RUNNER_TEMP/rank-before.xml" "$RUNNER_TEMP/rank-after.xml"
echo "Learning off: counters unchanged."
