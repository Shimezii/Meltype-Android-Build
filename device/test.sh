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
longs={e.get("name"):int(e.get("value")) for e in ET.parse(sys.argv[1]).getroot() if e.tag=="long"}
assert longs["press.v1.ja-letters.A"] == 2
assert longs["press.v1.ja-letters.Delete"] == 1

PY

# Special keys are recorded even when they produce no character.
python3 - "$pkg" <<'PYKEY'
import subprocess as sp, re, sys, time, xml.etree.ElementTree as ET
def adb(*a):return sp.check_output(["adb",*a],text=True,timeout=45)
def counts():
    return {e.get("name"):int(e.get("value")) for e in ET.fromstring(adb("exec-out","run-as",sys.argv[1],"cat","shared_prefs/lab01.xml")) if e.tag=="long"}
for key in ("Shift","Space","SwitchMode"):
    log=adb("logcat","-d","-s","LabTestKey:I","-v","raw")
    hits=re.findall(r"physical QWERTYKey"+key+r" (\d+) (\d+)",log)
    assert hits,key
    before=counts()
    adb("shell","input","tap",*hits[-1])
    time.sleep(1)
    after=counts()
    field="press.v1.ja-letters."+key
    assert after.get(field,0)==before.get(field,0)+1,(key,before,after)
print("PASS frequency for Shift, Space, numeric mode switch")
PYKEY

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

python3 device/settings_ui.py
