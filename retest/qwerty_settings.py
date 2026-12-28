"""Only run against the disposable emulator with the test build."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

pkg = "com.kazumaproject.markdownhelperkeyboard.shimezii.lab"
main_act = pkg + "/com.kazumaproject.markdownhelperkeyboard.setting_activity.MainActivity"
legacy_act = pkg + "/lab.sumire.LabActivity"


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=45)


def tree():
    adb("shell", "uiautomator", "dump", "/sdcard/settings.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/settings.xml"))


def _match_set(label):
    return set(label) if isinstance(label, (tuple, list, set)) else {label}


def find(label, attribute="text", scroll=False):
    targets = _match_set(label)
    last = None
    steps = 12 if scroll else 6
    for i in range(steps):
        last = tree()
        node = next((n for n in last.iter() if n.get(attribute) in targets), None)
        if node is not None:
            return node
        if scroll:
            results = next((n for n in last.iter() if n.get("resource-id") == pkg + ":id/setting_search_result_recycler_view"), None)
            if results is not None:
                left, top, right, bottom = map(int, re.findall(r"\d+", results.get("bounds", "")))
                x = str((left + right) // 2)
                y1, y2 = str(top + (bottom-top)*4//5), str(top + (bottom-top)//5)
                adb("shell", "input", "swipe", x, y1, x, y2, "450") if i < 8 else adb("shell", "input", "swipe", x, y2, x, y1, "450")
            elif i < 6:
                adb("shell", "input", "swipe", "540", "1600", "540", "1050", "450")
            else:
                adb("shell", "input", "swipe", "540", "1050", "540", "1600", "450")
        time.sleep(0.75)
    if last is not None:
        print("Window hierarchy:", [(n.get("package"), n.get("class"), n.get("text")) for n in last.iter()], flush=True)
    raise AssertionError(f"Missing setting: {label}")


def assert_absent(label):
    targets = _match_set(label)
    root = tree()
    found = [n.get("text") for n in root.iter() if n.get("text") in targets]
    assert not found, f"Unexpected UI element present: {found}"


def tap(label, attribute="text", scroll=False):
    node = find(label, attribute, scroll)
    x, y, r, b = map(int, re.findall(r"\d+", node.get("bounds", "")))
    adb("shell", "input", "tap", str((x + r) // 2), str((y + b) // 2))
    time.sleep(0.8)


def scroll_top():
    for _ in range(4):
        adb("shell", "input", "swipe", "540", "650", "540", "1800", "250")
        time.sleep(0.35)


CAT_THEME = ("テーマ", "Theme")
CAT_CONV = ("変換・入力補正", "Text correction")
CAT_AI = ("AI変換", "AI conversion")
CAT_DICT = ("辞書", "Dictionary")
CAT_CLIP = ("クリップボード", "Clipboard")
CAT_STATS = "入力統計"


def back_to_home():
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.9)
    scroll_top()
    find(CAT_THEME, scroll=True)


# Fresh emulator, same migrated settings as the full test.
adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")
ime = pkg + "/com.kazumaproject.markdownhelperkeyboard.ime_service.IMEService"
adb("shell", "ime", "enable", ime)
adb("shell", "ime", "set", ime)
adb("shell", "am", "force-stop", pkg)
adb("shell", "run-as", pkg, "mkdir", "-p", "shared_prefs")
seed = '<map><boolean name="size" value="true" /><int name="height" value="300" /><int name="width" value="95" /></map>'
subprocess.run(["adb", "shell", f"run-as {pkg} sh -c 'cat >shared_prefs/lab01.xml'"], input=seed, text=True, check=True)

# QWERTY-only screens: use searchable destinations, not optional home favourites.
# The previous test assumed "Size and position" was pinned. A clean emulator
# can legitimately have different frequent settings.
def reopen_home():
    adb("shell", "am", "force-stop", pkg)
    # The prior failed run was obscured by a system Quickstep ANR, not an IME crash.
    # Recover the disposable launcher process once; never dismiss an app-under-test ANR.
    adb("shell", "am", "start", "-W", "-n", main_act)
    time.sleep(3)
    page = tree()
    if any(n.get("text") in ("Quickstep isn't responding", "Quickstep は応答していません") and n.get("package") == "android" for n in page.iter()):
        tap(("Close app", "アプリを閉じる"))
        adb("shell", "am", "start", "-W", "-n", main_act)
        time.sleep(3)
    find(CAT_THEME, scroll=True)
    scroll_top()


def open_search_result(query, titles):
    tap(pkg + ":id/setting_home_search_button", attribute="resource-id")
    tap(pkg + ":id/setting_search_input", attribute="resource-id")
    adb("shell", "input", "text", query.replace(" ", "%s"))
    # Search automatically opens the IME; hide it only if the window manager
    # reports it visible, otherwise BACK would leave the search screen.
    time.sleep(1.5)
    state = adb("shell", "dumpsys", "input_method")
    if re.search(r"\bmInputShown=true\b", state):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.5)
    find(pkg + ":id/setting_search_input", attribute="resource-id")
    tap(titles, scroll=True)


reopen_home()
open_search_result("position and size", ("位置とサイズの設定(縦画面)", "Position and Size", "サイズ・位置", "Size and position", "キーボードのサイズ", "Keyboard Size"))
# A legacy search hit may first open its enclosing category. Verify the
# actual editor by its unique orientation control, not the shared toolbar title.
orientation_id = pkg + ":id/keyboard_layout_orientation_selector"
if not any(n.get("resource-id") == orientation_id for n in tree().iter()):
    tap(("位置とサイズの設定(縦画面)", "Position and Size"), scroll=True)
find(orientation_id, attribute="resource-id")
root = tree()
assert not any(n.get("resource-id") == pkg + ":id/keyboard_layout_type_selector" for n in root.iter()), "Unexpected layout selector"
assert_absent(("TenKey", "スミレ入力 β", "Sumire β", "ローマ字 QWERTY", "Romaji QWERTY", "モールス", "Morse", "分割キーボードの位置とサイズ", "Split keyboard position and size"))
# UIAutomator versions can normalize repeated spaces; compare normalized text.
for _ in range(9):
    labels = [" ".join((n.get("text") or "").split()) for n in tree().iter()]
    if any(label in ("高さ: 300 dp 幅: 95%", "Height: 300 dp Width: 95%") for label in labels):
        break
    adb("shell", "input", "swipe", "540", "1600", "540", "1000", "450")
    time.sleep(0.6)
else:
    raise AssertionError(f"ROMAJI migrated size not shown: {labels}")
print("PASS ROMAJI-only size/position screen reads migrated size", flush=True)

# The legacy keyboard list remains reachable through a verified search alias.
reopen_home()
open_search_result("list keyboards", ("キーボードの選択", "Keyboard Selection", "キーボード一覧", "List Keyboards", "キーボードの一覧", "Keyboard list"))
if not any(n.get("resource-id") == pkg + ":id/keyboard_name" for n in tree().iter()):
    tap(("キーボードの選択", "Keyboard Selection", "キーボード一覧", "List Keyboards", "キーボードの一覧", "Keyboard list"), scroll=True)
node=find(pkg + ":id/keyboard_name", attribute="resource-id")
assert node.get("text") in ("QWERTY（ローマ字）", "QWERTY (Romaji)"), node.attrib
rows=[n for n in tree().iter() if n.get("resource-id")==pkg+":id/keyboard_name"]
assert len(rows)==1, [n.attrib for n in rows]
assert_absent(("並べ替え", "Reorder", "かな（12キー）", "日本語 - 50音", "スミレ入力", "QWERTY（英字）", "モールス"))
print("PASS fixed ROMAJI keyboard list, no alternate layouts or reorder", flush=True)

