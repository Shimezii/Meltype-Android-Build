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
shell('am','start','-W','-n',pkg+'/lab.sumire.LabActivity')
time.sleep(8)
for _ in range(4):
    t=ui()
    wait=next((e for e in t.iter() if e.get('text') in ('Wait','Close app','OK')),None)
    if wait is None: break
    tap(wait)
    shell('am','start','-W','-n',pkg+'/lab.sumire.LabActivity')
    time.sleep(2)
print("Setup", [e.get("text") for e in ui().iter() if e.get("text")][:14], flush=True)
tap(field())
time.sleep(8)
keys={}
for line in adb('logcat','-d','-s','LabTestKey:I','-v','raw').splitlines():
    if re.fullmatch('[a-z] [0-9]+ [0-9]+',line):
        c,x,y=line.split()
        if int(x)>0 and int(y)>0: keys[c]=(x,y)
print('Keys found',keys,flush=True)
def type_word(word):
    for c in word:
        shell('input','tap',*keys[c])
        time.sleep(.42)
    time.sleep(1)
def events():
    return adb('logcat','-d','-s','LabTestKey:I','-v','raw')
type_word('kuwa')
report=events()
print('Events',report[-650:],flush=True)
print('Composing',field().get('text'),flush=True)
hits=re.findall(r'candidate (\d+) (\d+)',report)
assert hits, 'No visible QWERTY suggestion'
shell('input','tap',*hits[-1])
time.sleep(1)
print('Selected',field().get('text'),flush=True)
assert 'stage 2' in events()
type_word('ai')
print('Continued',field().get('text'), events()[-250:],flush=True)
assert 'stage 3' in events()
print('PASS QWERTY → くわ → QWERTY → あい')
