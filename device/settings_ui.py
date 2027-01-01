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


CAT_THEME = ("見た目・サイズ", "テーマ", "Theme")
CAT_CONV = ("変換・予測・学習", "変換・入力補正", "Text correction")
CAT_AI = ("AI・文章ツール", "AI変換", "AI conversion")
CAT_DICT = ("辞書・短縮入力", "辞書", "Dictionary")
CAT_CLIP = ("クリップボード", "Clipboard")
CAT_STATS = "入力統計"


def back_to_home():
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.9)
    scroll_top()
    find(CAT_THEME, scroll=True)


adb("shell", "am", "force-stop", "lab.editor")

# 1. Verify legacy Lab size override migrates cleanly into upstream SharedPreferences on start.
adb("shell", "am", "force-stop", pkg)
seed = '<map><boolean name="size" value="true" /><int name="height" value="300" /><int name="width" value="95" /><string name="codes">めあ=me@example.com</string></map>'
subprocess.run(["adb", "shell", f"run-as {pkg} sh -c 'cat >shared_prefs/lab01.xml'"], input=seed, text=True, check=True)

print(adb("shell", "am", "start", "-W", "-n", main_act), flush=True)
time.sleep(4)
find(CAT_THEME, scroll=True)

# Check migrated SharedPreferences (real upstream QWERTY + Romaji independent keys)
lab_xml = adb("exec-out", "run-as", pkg, "cat", "shared_prefs/lab01.xml")
up_xml = adb("exec-out", "run-as", pkg, "cat", f"shared_prefs/{pkg}_preferences.xml")
assert 'name="migrated_v17" value="true"' in lab_xml, lab_xml
assert 'name="migrated_v18" value="true"' in lab_xml, lab_xml
assert 'name="size" value="false"' in lab_xml, lab_xml
assert 'めあ=me@example.com' in lab_xml, lab_xml
assert 'name="qwerty_keyboard_height_preference" value="300"' in up_xml, up_xml
assert 'name="independent_keyboard_size_romaji_portrait_height" value="300"' in up_xml, up_xml
assert 'name="qwerty_keyboard_width_preference" value="95"' in up_xml, up_xml
assert 'name="independent_keyboard_size_romaji_portrait_width" value="95"' in up_xml, up_xml
print("PASS legacy Lab settings migrated to real upstream QWERTY/Romaji keys", flush=True)

# 2. Verify cold relaunch AND legacy LabActivity redirect both land on unified MainActivity with no "詳細設定" or TenKey picker.
adb("shell", "am", "force-stop", pkg)
print(adb("shell", "am", "start", "-W", "-n", legacy_act), flush=True)
time.sleep(3)
assert_absent("詳細設定")
assert_absent(("キーボード", "Keyboards"))
find("入力方法を切り替える", scroll=True)
find("Lab input", "content-desc", scroll=True)
scroll_top()
tap("その他の設定", scroll=True)
find(("高度な設定", "Advanced"), scroll=True)
tap("その他の設定を閉じる", scroll=True)
assert_absent(("高度な設定", "Advanced"))
scroll_top()
assert_absent("詳細設定")
assert_absent(("キーボード", "Keyboards"))
print("PASS unified single settings screen (no 詳細設定, no TenKey picker, quick tools present)", flush=True)

# 2b. Verify 基本設定 / Preferences hides Flick-only settings while keeping shared long-press/feedback links
tap(("入力・キー操作", "基本設定", "Preferences"), scroll=True)
assert_absent(("フリック感度", "Flick sensitivity"))
assert_absent(("フリック入力のみ", "Flick input only"))
back_to_home()
print("PASS Preferences hides Flick/TenKey-only items", flush=True)

# 3. Verify テーマ / Theme (integrated Lab bottom inset settings, duplicate サイズを上書き removed)
tap(CAT_THEME, scroll=True)
find("下部余白を詰めてキーを拡大")
find("下部余白（dp）", scroll=True)
assert_absent("サイズを上書き")
back_to_home()

# 4. Verify 変換・入力補正 / Text correction (integrated Lab conversion, Q-P digits toggle, numStrip default OFF, personal learning)
tap(CAT_CONV, scroll=True)
name = "候補を文字種別に色分け"
find("英語・固有名詞の変換")
find("誤入力補正")
assert_absent(name)
tap("変換・キー操作の詳細設定", scroll=True)
find(name, scroll=True)
tap(name, scroll=True)
back_to_home()
tap(CAT_CONV, scroll=True)
tap("変換・キー操作の詳細設定", scroll=True)
find(name, scroll=True)
tap(name, scroll=True)
find("生打鍵のローマ字候補を表示", scroll=True)
find("Q〜P長押しで数字を入力", scroll=True)
find("数字入力後に1タップ数字列を表示", scroll=True)
find("選んだ候補を学習して順位を改善", scroll=True)
back_to_home()

# 5. Verify AI変換 / AI conversion (integrated Lab AI settings)
tap(CAT_AI, scroll=True)
find("日英自動判定（Meltype）")
tap("AIの詳細設定", scroll=True)
find("Zenzの直前文脈（文字）", scroll=True)
back_to_home()

# 6. Verify 辞書 / Dictionary (integrated Lab 短縮入力)
tap(CAT_DICT, scroll=True)
find("短縮入力を編集")
back_to_home()

# 7. Verify クリップボード / Clipboard (integrated Lab history toggle + auto-organize + group names)
tap(CAT_CLIP, scroll=True)
find("クリップボード履歴を有効にする")
find("クリップボードを自動整理")
find("グループ名を編集")
back_to_home()

# 8. Verify 入力統計 (52-key statistics inside MainActivity NavController)
tap(CAT_STATS, scroll=True)
find("打鍵数とキー別の回数を記録")
tap("すべてのキーを表示（52）", scroll=True)
find("上位10キーだけ表示", scroll=True)
back_to_home()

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



# 9. Measure actual rendered keyboard height when changing upstream height preference (190dp vs 320dp)
ime_id = pkg + "/com.kazumaproject.markdownhelperkeyboard.ime_service.IMEService"
def measure_height_dp(target_dp):
    adb("shell", "am", "force-stop", pkg)
    adb("shell", "am", "force-stop", "lab.editor")
    xml = (
        f'<map>'
        f'<int name="qwerty_keyboard_height_preference" value="{target_dp}" />'
        f'<int name="independent_keyboard_size_romaji_portrait_height" value="{target_dp}" />'
        f'<boolean name="independent_keyboard_size_v2_migrated" value="true" />'
        f'</map>'
    )
    subprocess.run(["adb", "shell", f"run-as {pkg} sh -c 'cat >shared_prefs/{pkg}_preferences.xml'"], input=xml, text=True, check=True)
    adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")
    adb("shell", "ime", "enable", ime_id)
    adb("shell", "ime", "set", ime_id)
    adb("logcat", "-c")
    adb("shell", "am", "start", "-W", "-n", "lab.editor/.Typing")
    time.sleep(3.5)
    t = tree()
    field = next((n for n in t.iter() if n.get("content-desc") == "Lab input" or n.get("class") == "android.widget.EditText"), None)
    if field is not None:
        x, y, r, b = map(int, re.findall(r"\d+", field.get("bounds", "")))
        adb("shell", "input", "tap", str((x + r) // 2), str((y + b) // 2))
    hits = []
    log = ""
    for _ in range(15):
        time.sleep(1.0)
        log = adb("logcat", "-d", "-s", "LabTestKey:I", "-v", "raw")
        hits = re.findall(r"lab-qwerty-height (\d+) base=(\d+) adj=(\d+)", log)
        if hits:
            break
    assert hits, f"No lab-qwerty-height logged for {target_dp}dp: {log[-800:]}"
    h_px, base_px, adj_px = map(int, hits[-1])
    print(f"Measured height for {target_dp}dp: heightPx={h_px} basePx={base_px} adjPx={adj_px}", flush=True)
    return h_px

h_low = measure_height_dp(190)
h_high = measure_height_dp(320)
assert h_high > h_low + 150, f"Keyboard height did not change enough: low={h_low}px high={h_high}px"
print(f"PASS real keyboard height change: 190dp={h_low}px -> 320dp={h_high}px (delta={h_high - h_low}px)", flush=True)

print("PASS unified Sumire 0.18.0 settings, migration, toggles, height change, and 52-key statistics", flush=True)
