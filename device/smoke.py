"""Tap real keys on the isolated test device. Never run on a personal device."""
import subprocess as sp, time, re, xml.etree.ElementTree as ET

def adb(*args):
    return sp.check_output(['adb',*args],text=True,timeout=45)
def shell(*args):
    return adb('shell',*args)
def ui():
    shell('uiautomator','dump','/sdcard/ui.xml')
    return ET.fromstring(adb('exec-out','cat','/sdcard/ui.xml'))
def tap(node):
    x,y,r,b=map(int,re.findall(r'\d+',node.attrib['bounds']))
    shell('input','tap',str((x+r)//2),str((y+b)//2))
def field():
    tree=ui()
    for e in tree.iter():
        if e.get('content-desc')=='Lab input' or e.get('class')=='android.widget.EditText':
            return e
    print(ET.tostring(tree, encoding='unicode')[:2500])
    raise RuntimeError('Test field missing')
pkg='com.kazumaproject.markdownhelperkeyboard.shimezii.lab01'
ime=pkg+'/com.kazumaproject.markdownhelperkeyboard.ime_service.IMEService'
shell('settings','put','secure','show_ime_with_hard_keyboard','1')
shell('ime','enable',ime)
shell('ime','set',ime)
shell('am','start','-W','-n','lab.editor/.Typing')
time.sleep(8)
for _ in range(4):
    t=ui()
    wait=next((e for e in t.iter() if e.get('text') in ('Wait','Close app','OK')),None)
    if wait is None: break
    tap(wait)
    shell('am','start','-W','-n','lab.editor/.Typing')
    time.sleep(2)
print("Setup", [e.get("text") for e in ui().iter() if e.get("text")][:14], flush=True)
tap(field())
time.sleep(8)
shell('input','tap','984','2170')
time.sleep(2)
keys={}
for line in adb('logcat','-d','-s','LabTestKey:I','-v','raw').splitlines():
    if re.fullmatch('[a-z] [0-9]+ [0-9]+',line):
        c,x,y=line.split()
        if int(x)>0 and int(y)>0: keys[c]=(x,y)
print('Keys found',keys,flush=True)
def type_word(word):
    for c in word:
        shell('input','swipe',*keys[c],*keys[c],'65')
        time.sleep(.42)
    time.sleep(1)
def events():
    return adb('logcat','-d','-s','LabTestKey:I','-v','raw')
print([l for l in shell("dumpsys","window","windows").splitlines() if "Window #" in l or "mFrame=" in l][:30])
import base64
def shot():
    data=base64.b64encode(sp.check_output(["adb","exec-out","screencap","-p"])).decode()
    for i in range(0,len(data),3000):print('SNAP'+data[i:i+3000])
shot()
print("popup",shell('dumpsys','window','windows').split('Window #6')[-1][:1800])
print(shell('dumpsys','window','windows').split('InputMethod')[-1][:500])
type_word('kuwa')
for x in adb('logcat','-d','-v','raw').splitlines():
    if re.search('qwerty|[Qq]werty|onReleased|setComposing|keyboardOrder|ku[w]?a|inputString|touched|[Cc]omposing|onKey|Error|warning:|KeyPress',x) and len(x)<350:
        print(x)
print("status",events().split('stage')[-1][:80])
print([x for x in shell('dumpsys','window','windows').splitlines() if 'mCurrentFocus' in x or 'InputMethod' in x][:12])
print([x for x in shell('dumpsys','input_method').splitlines() if 'mInputShown' in x or 'mCurFocusedWindow' in x or 'mCurId' in x or 'mInputStarted' in x or 'mCurAttribute' in x or 'mShowRequested' in x or 'mInputViewShown' in x][:20])
print('keys', [x for x in events().splitlines() if 'stage' in x or 'candidate' in x])

report=events()
print('Events',report[-650:],flush=True)
print('Composing',field().get('text'),flush=True)
hits=re.findall(r'candidate (\d+) (\d+)',report)
assert hits, 'No visible QWERTY suggestion'
shell('input','tap',*hits[-1])
time.sleep(1)
print('Selected',field().get('text'),flush=True)
assert 'QWERTY' in field().get('text','')
type_word('ai')
print('Continued',field().get('text'), events()[-250:],flush=True)
assert 'あい' in field().get('text','')
print('PASS QWERTY → くわ → QWERTY → あい')
