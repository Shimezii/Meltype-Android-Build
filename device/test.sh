#!/usr/bin/env bash
set -eu
pkg=com.kazumaproject.markdownhelperkeyboard.shimezii.lab01
adb shell run-as "$pkg" mkdir -p shared_prefs
echo '<map><boolean name="stats" value="true" /><boolean name="learn" value="true" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
python3 device/smoke.py
adb shell run-as "$pkg" cat shared_prefs/lab01.xml | grep -E 'name="(heat[a-z]|strokes|deletes|k1[a-z])"'
