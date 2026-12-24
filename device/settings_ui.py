"""Only run against the disposable emulator with the test build."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

pkg="com.kazumaproject.markdownhelperkeyboard.shimezii.lab"

def adb(*args):
    return subprocess.check_output(["adb",*args],text=True,timeout=45)

def tree():
    adb("shell","uiautomator","dump","/sdcard/settings.xml")
    return ET.fromstring(adb("exec-out","cat","/sdcard/settings.xml"))

def find(label, attribute="text", scroll=False):
    last=None
    for i in range(8):
        last=tree()
        node=next((n for n in last.iter() if n.get(attribute)==label),None)
        if node is not None:return node
        if scroll:adb("shell","input","swipe","540","1800","540","650","300")
        time.sleep(.75)
    if last is not None:
        print("Window hierarchy:", [(n.get("package"),n.get("class"),n.get("text")) for n in last.iter()][:35],flush=True)
    raise AssertionError(f"Missing setting: {label}")

def assert_header(label):
    node=find(label)
    bounds=list(map(int,re.findall(r"\d+",node.get("bounds",""))))
    log=adb("logcat","-d","-s","LabTestInsets:I","-v","raw")
    hits=re.findall(r"^(\d+) (\d+) (\d+)$",log,re.M)
    assert hits,"Insets were not dispatched"
    top,bottom,ime=map(int,hits[-1])
    assert top>0 and bounds[1]>=top,(label,bounds,top)
    print(f"PASS header {label} starts at {bounds[1]}, status bar inset {top}")

def tap(label,attribute="text",scroll=False):
    node=find(label,attribute,scroll)
    x,y,r,b=map(int,re.findall(r"\d+",node.get("bounds","")))
    adb("shell","input","tap",str((x+r)//2),str((y+b)//2))
    time.sleep(.5)

def back():
    tap("設定へ戻る","content-desc")
    find("AI・日英判定")

adb("shell","am","force-stop","lab.editor")
# Enable emulated gesture navigation if the image offers the standard Android overlay.
if adb("shell","settings","get","secure","navigation_mode").strip()!="2":
    try:
        adb("shell","cmd","overlay","enable-exclusive","--category","com.android.internal.systemui.navbar.gestural")
        time.sleep(2)
    except subprocess.CalledProcessError:
        print("Gesture navigation overlay unavailable")
gestural=adb("shell","settings","get","secure","navigation_mode").strip()=="2"
# Start a fresh settings task, not a retained IME/overlay or prior settings page.
adb("shell","am","force-stop",pkg)
# 'am start' already creates a task when invoked from the shell after force-stop.
# Do not pass unsupported named flags (API 35 rejected --activity-new-task).
print(adb("shell","am","start","-W","-n",pkg+"/lab.sumire.LabActivity"),flush=True)
time.sleep(4)
assert_header("設定")
# Open again after process death to guard against cold-start crashes.
adb("shell","am","force-stop",pkg)
print(adb("shell","am","start","-W","-n",pkg+"/lab.sumire.LabActivity"),flush=True)
time.sleep(2)
assert_header("設定")
print("PASS settings cold start and relaunch",flush=True)
tap("AI・日英判定")
assert_header("AI・日英判定")
find("Meltype Core（日英自動判定）")
find("Zenzの直前文脈（文字）","content-desc",True)
find("Zenzの待ち時間（ms）","content-desc",True)
adb("shell","input","keyevent","KEYCODE_BACK")
time.sleep(.7)
assert_header("設定")
if gestural:
    tap("AI・日英判定")
    w,h=map(int,re.findall(r"(\d+)x(\d+)",adb("shell","wm","size"))[-1])
    adb("shell","input","swipe","1",str(h//2),str(w//3),str(h//2),"400")
    time.sleep(1)
    assert_header("設定")
    print("PASS edge-swipe gesture navigation")
else:
    print("Gesture overlay not active; only system Back key tested")
tap("変換・入力補助")
name="候補を文字種別に色分け"
before=find(name).get("checked")
tap(name)
assert find(name).get("checked")!=before
back()
tap("変換・入力補助")
assert find(name).get("checked")!=before
tap(name)
assert find(name).get("checked")==before
find("生打鍵のローマ字候補を表示",scroll=True)
find("QWERTY長押し時間（ms）","content-desc",True)
find("数字入力後に1タップ数字列を表示",scroll=True)
back()
tap("個人学習")
find("選んだ候補を学習して順位を改善")
back()
tap("短縮入力")
find("短縮入力を保存",scroll=True)
back()
tap("クリップボード",scroll=True)
find("クリップボードを自動整理")
find("グループ名を保存",scroll=True)
back()
tap("キー配列・外観",scroll=True)
find("下部余白を詰めてキーを拡大")
find("下部余白（dp）","content-desc",True)
find("サイズを上書き",scroll=True)
back()
tap("入力統計",scroll=True)
find("打鍵数とキー別の回数を記録")
tap("すべてのキーを表示（52）",scroll=True)
find("上位10キーだけ表示",scroll=True)
back()
print("PASS settings navigation, persisted toggle, number/clipboard controls, all-key statistics and Zenz delay control")
