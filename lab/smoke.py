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
    return next(e for e in ui().iter() if e.get('content-desc')=='Lab input')
pkg='com.kazumaproject.markdownhelperkeyboard.shimezii.lab01'
ime=pkg+'/com.kazumaproject.markdownhelperkeyboard.ime_service.IMEService'
shell('settings','put','secure','show_ime_with_hard_keyboard','1')
shell('ime','enable',ime)
shell('ime','set',ime)
shell('am','start','-W','-n',pkg+'/lab.sumire.LabActivity')
time.sleep(4)
tap(field())
time.sleep(8)
keys={}
for line in adb('logcat','-d','-s','LabTestKey:I','-v','raw').splitlines():
    if re.fullmatch('[a-z] [0-9]+ [0-9]+',line):
        c,x,y=line.split()
        keys[c]=(x,y)
print('Keys found',keys,flush=True)
def type_word(word):
    for c in word:
        shell('input','tap',*keys[c])
        time.sleep(.42)
    time.sleep(1)
type_word('kuwa')
print('Composing',field().get('text'),flush=True)
assert 'くわ' in field().get('text','')
candidate=next(e for e in ui().iter() if e.get('text')=='QWERTY')
tap(candidate)
time.sleep(1)
assert 'QWERTY' in field().get('text','')
type_word('ai')
assert 'あい' in field().get('text','')
print('PASS QWERTY → くわ → QWERTY → あい')
