#!/system/bin/sh
# Run once under adb shell or su, before opening the new keyboard.
set -eu
base=com.kazumaproject.markdownhelperkeyboard.shimezii
dst=$base.lab
src=$base.lab02
if ! run-as "$src" id >/dev/null 2>&1; then src=$base.lab01; fi
run-as "$src" id >/dev/null
run-as "$dst" id >/dev/null
echo "Copying settings: $src -> $dst"
am force-stop --user 0 "$src"
am force-stop --user 0 "$dst"
run-as "$src" test -d shared_prefs
run-as "$dst" sh -c 'test ! -e shared_prefs && test ! -e import_tmp && mkdir import_tmp' || { echo 'Destination already has settings. Stopped.'; exit 1; }
set -o pipefail
run-as "$src" tar cf - shared_prefs | run-as "$dst" tar xf - -C import_tmp
run-as "$dst" sh -c '
set -eu
cd import_tmp/shared_prefs
for f in "$1"*.xml; do
  if [ -f "$f" ]; then mv "$f" "$2${f#"$1"}"; fi
done
test -n "$(ls -A)"
cd ../..
mv import_tmp/shared_prefs shared_prefs
rmdir import_tmp
' sh "$src" "$dst"
echo "Preferences copied. Original app retained."
