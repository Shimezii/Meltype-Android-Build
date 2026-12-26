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
pkg='com.kazumaproject.markdownhelperkeyboard.shimezii.lab'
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
# Pixel 6 API 35 AVD shows Sumire's physical-keyboard dock first.
if 'PopupWindow:' in shell('dumpsys','window','windows'):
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
# Release uses standard QWERTY; check physical key order in each row.
assert len(keys)==26, keys
for row in ('qwertyuiop','asdfghjkl','zxcvbnm'):
    assert sorted(row,key=lambda c:int(keys[c][0]))==list(row), keys
    assert len({keys[c][1] for c in row})==1, keys
type_word('kuwa')
report=events()
print('Events',report[-650:],flush=True)
print('Composing',field().get('text'),flush=True)
assert field().get('text')=='くわ'
hits=re.findall(r'candidate (\d+) (\d+)',report)
assert hits, 'No visible QWERTY suggestion'
shell('input','tap',*hits[-1])
time.sleep(1)
print('Selected',field().get('text'),flush=True)
assert field().get('text')=='QWERTY'
type_word('ai')
print('Continued',field().get('text'), events()[-250:],flush=True)
assert field().get('text')=='QWERTYあい'
assert 'ai-candidates' in events(), 'Both AI and ai candidates must be available without English mode'
print('PASS QWERTY → くわ → QWERTY → あい')

shell('input','swipe','990',keys['m'][1],'990',keys['m'][1],'65')
time.sleep(1)
edited=field().get('text')
print('Backspace',edited,flush=True)
assert edited=='QWERTYあ'
type_word('i')
assert field().get('text')=='QWERTYあい'
print('PASS delete and retype')

# Start a new composition in a fresh instance of the disposable editor.
shell("am","force-stop","lab.editor")
shell("am","start","-W","-n","lab.editor/.Typing")
time.sleep(2)
tap(field())
time.sleep(3)
if 'PopupWindow:' in shell('dumpsys','window','windows'):
    shell('input','tap','984','2170')
    time.sleep(2)
type_word('ssd')
text=field().get('text')
print('SSD preview',text,flush=True)
assert text=='SSD',text

import sys
if len(sys.argv)>1:
    shell('am','force-stop','lab.editor')
    shell('am','start','-W','-n','lab.editor/.Typing')
    time.sleep(2)
    tap(field())
    time.sleep(3)
    if 'PopupWindow:' in shell('dumpsys','window','windows'):
        shell('input','tap','984','2170')
        time.sleep(2)
    type_word('software')
    for _ in range(16):
        if 'core-ok' in events(): break
        time.sleep(.5)
    print('Core result',events()[-450:],flush=True)
    assert 'core-ok' in events()
    assert field().get('text')

    def expect(value):
        actual=field().get('text')
        print('Preview',repr(actual),'expected',repr(value),flush=True)
        assert actual==value, actual
    def refresh_keys(require_layout=False):
        latest={}
        for line in events().splitlines():
            if re.fullmatch('[a-z] [0-9]+ [0-9]+',line):
                c,x,y=line.split()
                if int(x)>0 and int(y)>0: latest[c]=(x,y)
        if len(latest)==26:
            keys.update(latest)
            return True
        return not require_layout
    def wait_keyboard():
        # The process/model can be ready before the input view is laid out.
        # Never use the previous process's coordinates after an IME restart.
        for _ in range(6):
            if refresh_keys(require_layout=True): return
            tap(field())
            time.sleep(2)
            if 'PopupWindow:' in shell('dumpsys','window','windows'):
                shell('input','tap','984','2170')
                time.sleep(2)
        assert refresh_keys(require_layout=True), 'Keyboard layout unavailable after restart'
    def fresh(private=False,input_type=1,ime_options=None):
        shell('am','force-stop','lab.editor')
        args=['--ez','private',str(private).lower(),'--ei','inputType',str(input_type)]
        if ime_options is not None: args+=['--ei','imeOptions',str(ime_options)]
        shell('am','start','-W','-n','lab.editor/.Typing',*args)
        time.sleep(2)
        tap(field())
        time.sleep(3)
        if 'PopupWindow:' in shell('dumpsys','window','windows'):
            shell('input','tap','984','2170')
            time.sleep(2)
        refresh_keys()
    expect('software')
    fresh()
    type_word('githubno')
    expect('GitHubの')
    shell('input','swipe','990',keys['m'][1],'990',keys['m'][1],'65')
    time.sleep(1)
    expect('GitHub')
    type_word('no')
    expect('GitHubの')
    fresh()
    type_word('cfexpresswo')
    expect('CFexpressを')
    fresh()
    type_word('kyouha')
    expect('きょうは')
    fresh()
    type_word('konnichiha')
    expect('こんにちは')
    fresh()
    type_word('annai')
    expect('あんない')
    fresh()
    for c in 'ssdnokakaku':
        shell('input','tap',*keys[c])
    time.sleep(2)
    expect('SSDのかかく')

    def check_gmail(name):
        # Validate every case against its own current editor, not a stale log line.
        for line in events().splitlines():
            if re.fullmatch('[a-z] [0-9]+ [0-9]+',line):
                c,x,y=line.split()
                if int(x)>0 and int(y)>0: keys[c]=(x,y)
        type_word('gmail')
        for _ in range(20):
            if 'gmail-both-lists' in events(): break
            time.sleep(.5)
        log=events()
        print(name,'Gmail preview',repr(field().get('text')),flush=True)
        if 'gmail-both-lists' not in log:
            print('Gmail fixture tail:',log[-2500:],flush=True)
        assert 'gmail-both-lists' in log, name+' Gmail missing from normal or expanded candidate list'
    adb('logcat','-c')
    fresh()
    check_gmail('Normal editor')
    print('PASS Gmail in both candidate lists')
    adb('logcat','-c')
    fresh(private=True)
    check_gmail('No personalized learning')
    assert 'fixture raw=' not in events(), 'Private editor retained a raw key trace'
    print('PASS read-only Gmail candidate in both lists, with learning prohibited')

    # Exact flags observed on the user's Google app and Bare Browser.
    for name, input_type, ime_options in (
        ('Google',0xac001,0x40000006),('Bare Browser',0x80011,0x12000002)):
        adb('logcat','-c')
        fresh(input_type=input_type,ime_options=ime_options)
        assert 'editor-policy READ_ONLY' in events(), name+' restricted editor policy'
        check_gmail(name)
        assert 'fixture raw=' not in events(), name+' retained raw key trace'
        print('PASS '+name+' flags: read-only Gmail candidate, no raw key trace',flush=True)

    # General literal recovery: known service name, unseen spelling with small kana,
    # and an arbitrary sequence that turns entirely into kana. Exercise both kinds of editor.
    for name, input_type, ime_options in (
        ('Normal',1,0),('Bare Browser',0x80011,0x12000002),('Google',0xac001,0x40000006)):
        for word in ('outlook','netflix','manakana'):
            adb('logcat','-c')
            fresh(input_type=input_type,ime_options=ime_options)
            type_word(word)
            for _ in range(20):
                if word+'-both-lists' in events(): break
                time.sleep(.5)
            print(name,word,repr(field().get('text')),flush=True)
            assert word+'-both-lists' in events(), (name,word,events()[-1500:])
            if name!='Normal':
                assert 'fixture raw=' not in events(), 'Restricted editor logged raw trace'
            print('PASS '+name+' '+word+' literal candidate in both lists',flush=True)

    # Phonetic readings, including Japanese suffixes, work without English mode or internet.
    for name,input_type,ime_options in (('Normal',1,0),('Bare Browser',0x80011,0x12000002)):
        for spelling,expected in (('maikurosofuto','Microsoft'),('fotoshoppu','Photoshop'),('sutorimingu','streaming'),('maikurosofutono','Microsoftの')):
            adb('logcat','-c')
            fresh(input_type=input_type,ime_options=ime_options)
            type_word(spelling)
            for _ in range(24):
                if expected+'-both-lists' in events(): break
                time.sleep(.5)
            assert expected+'-both-lists' in events(), (name,spelling,expected,field().get('text'),events()[-1300:])
            print('PASS '+name+' phonetic '+expected,flush=True)

    # Expanded phonetic readings (message, storage, monitor, license) and general mixed words (eマウント, Cドライブ, F値/f値).
    for spelling,expected in (('messeji','message'),('sutoreji','storage'),('monita','monitor'),('raisensu','license'),('emaunnto','eマウント'),('cdoraibu','Cドライブ'),('efuchi','F値')):
        adb('logcat','-c')
        fresh()
        type_word(spelling)
        for _ in range(24):
            if expected+'-both-lists' in events(): break
            time.sleep(.5)
        log=events()
        assert expected+'-both-lists' in log, (spelling,expected,field().get('text'),log[-1300:])
        if spelling=='emaunnto':
            assert 'order-emaunto-ok' in log, ('eマウント must outrank amount and omit emaunnto',log[-1300:])
        if spelling=='efuchi':
            assert 'f値-both-lists' in log, ('f値 missing alongside F値',log[-1300:])
        print('PASS expanded/mixed '+expected,flush=True)

    # 0.20.0: Japanese #1 protection against forced AI* split and weak ReadingIndex candidates (あいこん / あいこんが).
    for spelling,marker in (('aikonn','order-aikon-ok'),('aikonga','order-aikonga-ok')):
        adb('logcat','-c')
        fresh()
        type_word(spelling)
        for _ in range(24):
            if marker in events(): break
            time.sleep(.5)
        log=events()
        assert marker in log, (spelling,marker,field().get('text'),log[-1300:])
        print('PASS Japanese #1 protection '+spelling+' -> '+marker,flush=True)

    # QWERTY long-press digits & decimal point (no double-tap replacement on 100) + transient 1-tap number bar.
    def long_press_xy(xy, ms=380):
        shell('input','swipe',xy[0],xy[1],xy[0],xy[1],str(ms))
        time.sleep(.6)
    adb('logcat','-c')
    fresh()
    layout_log=events()
    # Globe key must be hidden while あa (SwitchRomajiEnglish) and 123 (SwitchMode) remain visible.
    assert 'physical QWERTYKeySwitchDefaultLayout ' not in layout_log, 'Globe key should be hidden'
    kuten_hits=re.findall(r'physical QWERTYKeyKuten (\d+) (\d+)',layout_log)
    switch_mode_hits=re.findall(r'physical QWERTYKeySwitchMode (\d+) (\d+)',layout_log)
    assert switch_mode_hits, '123 switch key missing'
    long_press_xy(keys['q'])
    long_press_xy(keys['p'])
    long_press_xy(keys['p'])
    expect('100')
    assert 'numstrip-active 100' not in events(), '1-tap number strip should default OFF in 0.17.0'
    if kuten_hits:
        long_press_xy(kuten_hits[-1])
        long_press_xy(keys['t'])
        expect('100.5')
    print('PASS QWERTY long-press 100 / 100.5, 1-tap number bar default OFF, and globe key removed',flush=True)

    # Password field (TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_PASSWORD = 0x81):
    # Q-P long-press digits and 123 number keyboard must work while Lab stays strictly OFF.
    adb('logcat','-c')
    fresh(input_type=0x81)
    assert 'editor-policy OFF' in events(), 'Password field must enforce EditorPolicy.OFF'
    long_press_xy(keys['q'])
    long_press_xy(keys['p'])
    # Switch to 123 number layout and tap top row (1, 2) then return to ABC.
    shell('input','tap',*switch_mode_hits[-1])
    time.sleep(.7)
    shell('input','tap',*keys['q'])
    time.sleep(.4)
    shell('input','tap',*keys['w'])
    time.sleep(.4)
    shell('input','tap',*switch_mode_hits[-1])
    time.sleep(.7)
    pw_log=events()
    assert 'fixture raw=' not in pw_log, 'Password field leaked raw trace'
    assert 'numstrip-active' not in pw_log, 'Password field leaked 1-tap number strip'
    pw_text=field().get('text') or ''
    assert len(pw_text)==4, ('Expected 4 password characters (1012), got', repr(pw_text))
    print('PASS password field Q-P long-press + 123 digit input with strict privacy',flush=True)

    fresh()
    type_word('miri')
    expect('みり')
    hits=re.findall(r'unit (\d+) (\d+)',events())
    assert hits, 'No visible mm suggestion'
    shell('input','tap',*hits[-1])
    time.sleep(1)
    expect('mm')

    fresh()
    adb('logcat','-c')
    type_word('softw')
    hits=re.findall(r'predict (\d+) (\d+)',events())
    assert hits, 'No visible software completion'
    shell('input','tap',*hits[-1])
    time.sleep(1)
    expect('software')

    if '--no-adaptive' in sys.argv: sys.exit(0)
    # Retrieve a learned word from an alias shorter than the stock English prefix limit.
    # Restart the IME to require loading the encrypted model from disk.
    for _ in range(20):
        if 'model-saved' in events() and 'learn-accepted' in events(): break
        time.sleep(.5)
    print("Learning fixture",events()[-1500:],flush=True)
    assert 'learn-accepted' in events(), 'Explicit candidate did not enter learning'
    assert 'model-saved' in events(), 'Encrypted save did not finish'
    shell('am','force-stop','lab.editor')
    shell('am','force-stop',pkg)
    adb('logcat','-c')
    shell('ime','enable',ime)
    shell('ime','set',ime)
    fresh()
    for _ in range(20):
        if 'model-load 復元済み' in events(): break
        time.sleep(.5)
    assert 'model-load 復元済み' in events(), events()[-1500:]
    # Re-establish focus and wait for the real layout after restarting the IME.
    tap(field())
    time.sleep(2)
    wait_keyboard()
    type_word('sof')
    for _ in range(12):
        if 'adaptive-ok' in events(): break
        time.sleep(.5)
    if field().get('text') in ('','Test',None) and 'adaptive-ok' not in events():
        tap(field())
        time.sleep(2)
        if 'PopupWindow:' in shell('dumpsys','window','windows'):
            shell('input','tap','984','2170')
            time.sleep(2)
        wait_keyboard()
        type_word('sof')
        for _ in range(12):
            if 'adaptive-ok' in events(): break
            time.sleep(.5)
    print('Restored fixture', [line for line in events().splitlines() if re.search('fixture raw=|model-load|adaptive-ok|predict ',line)][-30:],flush=True)
    print('Restored editor text',repr(field().get('text')),flush=True)
    assert 'adaptive-ok' in events(), 'Learned completion not restored'
    hits=re.findall(r'predict (\d+) (\d+)',events())
    assert hits, 'Learned completion not visible'
    shell('input','tap',*hits[-1])
    time.sleep(1)
    expect('software')
    print('PASS learned completion restored and selected offline',flush=True)
