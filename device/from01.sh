#!/system/bin/sh
# Only migrate the main user's Lab 0.1 settings. Never delete either copy.
set -eu
set -o pipefail
dst=com.kazumaproject.markdownhelperkeyboard.shimezii.lab
src=${dst}01
test "$(am get-current-user)" = 0
run-as "$dst" id >/dev/null
case "${1:-copy}" in
restore)
  am force-stop --user 0 "$dst"
  run-as "$dst" sh -c '
    set -eu
    test -d files/pre_lab01/shared_prefs
    test ! -e files/pre_lab01/after_copy
    mv shared_prefs files/pre_lab01/after_copy
    mv files/pre_lab01/shared_prefs shared_prefs || { mv files/pre_lab01/after_copy shared_prefs; exit 1; }
  '
  echo "Restored previous 0.3 settings."
  exit 0 ;;
copy) ;;
*) exit 2 ;;
esac
run-as "$src" id >/dev/null
am force-stop --user 0 "$src"
am force-stop --user 0 "$dst"
run-as "$src" sh -c 'test -d shared_prefs && ls shared_prefs/*.xml >/dev/null'
run-as "$dst" sh -c 'mkdir -p files && mkdir files/pre_lab01 && mkdir files/pre_lab01/stage' || { echo "Backup exists or unavailable. Stopped."; exit 1; }
run-as "$src" tar cf - shared_prefs | run-as "$dst" tar xf - -C files/pre_lab01/stage
run-as "$dst" sh -c '
set -eu
cd files/pre_lab01/stage/shared_prefs
ls *.xml >/dev/null
for f in "$1"*.xml "$1"*.xml.bak; do
  if [ -f "$f" ]; then
    new="$2${f#"$1"}"
    test ! -e "$new"
    mv "$f" "$new"
  fi
done
cd ../../../..
mkdir -p shared_prefs
mv shared_prefs files/pre_lab01/shared_prefs
mv files/pre_lab01/stage/shared_prefs shared_prefs || { mv files/pre_lab01/shared_prefs shared_prefs; exit 1; }
' sh "$src" "$dst"
echo "0.1 -> 0.3 OK. Previous 0.3 settings backed up."
