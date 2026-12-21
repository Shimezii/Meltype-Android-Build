set -e
pkg=com.kazumaproject.markdownhelperkeyboard.shimezii.lab01
adb shell run-as "$pkg" mkdir -p shared_prefs
echo '<map><boolean name="mel" value="false" /></map>' | adb shell "run-as $pkg sh -c 'cat >shared_prefs/lab01.xml'"
python3 device/smoke.py
