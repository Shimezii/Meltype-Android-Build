set -eu
pkg=com.kazumaproject.markdownhelperkeyboard.shimezii.lab
adb install 1.apk
adb install 2.apk
adb shell run-as "${pkg}02" mkdir shared_prefs
adb shell "run-as ${pkg}02 sh -c 'echo kept > shared_prefs/lab01.xml; echo yes > shared_prefs/${pkg}02_preferences.xml'"
adb push device/migrate.sh /data/local/tmp/migrate.sh
adb shell sh /data/local/tmp/migrate.sh
adb install -r 3.apk
adb shell run-as "$pkg" cat shared_prefs/lab01.xml | grep kept
adb shell run-as "$pkg" cat shared_prefs/${pkg}_preferences.xml | grep yes
adb shell run-as "${pkg}02" cat shared_prefs/lab01.xml | grep kept
if adb shell sh /data/local/tmp/migrate.sh; then exit 1; fi

adb install 4.apk
adb shell run-as "${pkg}01" mkdir shared_prefs
adb shell "run-as ${pkg}01 sh -c 'echo main > shared_prefs/lab01.xml; echo original > shared_prefs/${pkg}01_preferences.xml'"
adb push device/from01.sh /data/local/tmp/from01.sh
adb shell sh /data/local/tmp/from01.sh
adb shell run-as "$pkg" cat shared_prefs/lab01.xml | grep main
adb shell run-as "$pkg" cat shared_prefs/${pkg}_preferences.xml | grep original
adb shell run-as "${pkg}01" cat shared_prefs/lab01.xml | grep main
if adb shell sh /data/local/tmp/from01.sh; then exit 1; fi
adb shell sh /data/local/tmp/from01.sh restore
adb shell run-as "$pkg" cat shared_prefs/lab01.xml | grep kept
adb shell run-as "$pkg" cat shared_prefs/${pkg}_preferences.xml | grep yes
