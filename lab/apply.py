"""Apply the integration to the exact upstream revision. Fail on drift."""
from pathlib import Path
from shutil import copy
import sys

src = Path(__file__).resolve().parent
root = Path(sys.argv[1])
abi = sys.argv[2]
app = root / 'app'
main = app / 'src/main'
package = main / 'java/com/kazumaproject/markdownhelperkeyboard'
q = root / 'qwerty_keyboard/src/main/java/com/kazumaproject/qwerty_keyboard/ui/QWERTYKeyboardView.kt'
ime = package / 'ime_service/IMEService.kt'
grad = app / 'build.gradle'
manifest = main / 'AndroidManifest.xml'
assert abi in ('arm64-v8a','x86_64')

def replace(file, old, new):
    s = file.read_text()
    if s.count(old) != 1:
        raise RuntimeError(f"{file}: {old[:64]} appears {s.count(old)} times")
    file.write_text(s.replace(old,new))

def after(file, anchor, body):
    replace(file,anchor,anchor+'\n'+body)

target = main/'java/lab/sumire'
target.mkdir(parents=True,exist_ok=True)
for name in ['Words.java','Mel.java','Lab.kt','Detector.kt','LabActivity.kt']:
    copy(src/name,target)
replace(grad,'applicationId "com.kazumaproject.markdownhelperkeyboard"',
        'applicationId "com.kazumaproject.markdownhelperkeyboard.shimezii.lab01"')
replace(grad,"include 'arm64-v8a', 'x86_64'",f"include '{abi}'")
replace(grad,'versionCode 990','versionCode = 1000 + (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInteger() * 3')
replace(grad,'versionName "1.7.199"','versionName "0.1.0-lab"')
manifest.write_text(manifest.read_text().replace('@string/app_name','Sumire Lab 0.1').replace('@string/title_activity_main','Sumire Lab 0.1'))
replace(manifest,'<activity-alias','''<provider android:name="lab.sumire.JudgeProvider"
            android:authorities="${applicationId}.judge"
            android:process=":judge" android:exported="false" />
        <activity android:name="lab.sumire.LabActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize"
            android:theme="@android:style/Theme.Material.Light.NoActionBar" />
        <activity-alias''')
replace(manifest,'android:targetActivity=".setting_activity.MainActivity"','android:targetActivity="lab.sumire.LabActivity"')
replace(main/'res/xml/method.xml','com.kazumaproject.markdownhelperkeyboard.setting_activity.MainActivity','lab.sumire.LabActivity')
replace(main/'res/xml/method.xml','@string/app_name','@string/lab_name')
(main/'res/values/lab.xml').write_text('<resources><string name="lab_name">Sumire Lab 0.1</string></resources>')

# Keep the upstream key listener, range handling and InputConnection writes.
after(ime,'private var romajiConverter: RomajiKanaConverter? = null','''
    private val labSession: lab.sumire.Lab by lazy { lab.sumire.Lab(this, ::refreshLabEnglish) }

    private fun refreshLabEnglish(reading:String) {
        if (!labSafe() || reading != currentCandidateStripInput || reading != inputString.value ||
            !isInputViewActive || staleCandidatesAwaitingEditorBoundaryRefresh || isHenkan.get()) return
        val next = labCandidates(reading, currentCandidateStripCandidates)
        if (next != currentCandidateStripCandidates) {
            currentCandidateStripCandidates = next
            currentCandidateStripFullCandidates = labCandidates(reading, currentCandidateStripFullCandidates)
            refreshCandidateStripContent()
        }
    }
    private fun labSafe() = !isPrivateMode && !currentInputType.isPassword() &&
        !suppressSuggestions && dictionaryInputConnection == null && !learningPausedForSession

    private fun labCandidates(input: String, original: List<Candidate>): List<Candidate> =
        runCatching {
            if (!labSafe() || input != inputString.value || isHenkan.get() ||
                stringInTail.get().isNotEmpty() || isBunsetsuCursorMoveSessionActive() ||
                (qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTYRomaji &&
                 qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTY)) original
            else labSession.enrich(input, original)
        }.getOrDefault(original)
''')
for anchor in ['override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {',
               'override fun onFinishInput() {','override fun onFinishInputView(finishingInput: Boolean) {']:
    after(ime,anchor,'        labSession.finish()')
after(ime,'super.onStartInputView(editorInfo, restarting)','        runCatching { labSession.begin(editorInfo) }')
replace(ime,'''currentCandidateStripCandidates = candidates
        currentCandidateStripFullCandidates = fullCandidates
        currentCandidateStripInput =''','''currentCandidateStripCandidates = labCandidates(input, candidates)
        currentCandidateStripFullCandidates = if (candidates === fullCandidates)
            currentCandidateStripCandidates else labCandidates(input, fullCandidates)
        currentCandidateStripInput =''')
replace(ime,'''handleQwertyKeyRelease(qwertyKey, tap, variations, GestureType.Tap)''','''val beforeLab = inputString.value
                    handleQwertyKeyRelease(qwertyKey, tap, variations, GestureType.Tap)
                    runCatching {
                        if (labSafe()) labSession.record(beforeLab, inputString.value, tap,
                            qwertyKey == QWERTYKey.QWERTYKeyDelete)
                    }''')
after(ime,'''private fun applyMainQwertySessionConfig(qwertyView: QWERTYKeyboardView) {''','''
        qwertyView.labSample = { c, x, y -> if (labSafe()) labSession.sample(c,x,y) }
        qwertyView.labOffset = { c -> if (labSafe()) labSession.offset(c) else null }
''')
after(ime,'val editTarget = sizeEditTarget(mode)\n        val independentTarget = independentSizeTarget(editTarget) ?: return legacy','''
        if (isPortrait && editTarget == KeyboardLayoutEditTarget.Romaji && !isKeyboardLayoutEditModeActive()) {
            val prefs = getSharedPreferences("lab01", 0)
            if (prefs.getBoolean("enabled",true) && prefs.getBoolean("size",false))
                return legacy.copy(qwertyHeightPref=prefs.getInt("height",280).coerceIn(200,380),
                    qwertyWidthPref=prefs.getInt("width",100).coerceIn(75,100))
        }''')
# Only remap an alphabetic hit to a neighbouring letter. Symbols and geometry edits are untouched.
replace(q,'    private fun findButtonUnder(x: Int, y: Int): View? {','''
    var labSample: ((Char, Float, Float) -> Unit)? = null
    var labOffset: ((Char) -> Pair<Float,Float>?)? = null

    private fun findButtonUnder(x: Int, y: Int): View? {
        val original = originalButtonUnder(x,y) ?: return null
        if (!geometry.isDefault || labOffset == null || qwertyMode.value != QWERTYMode.Default) return original
        return runCatching {
            val ch = (original as? QWERTYButton)?.glideKeyCharOrNull() ?: return original
            if (ch !in 'a'..'z') return original
            val delta = labOffset?.invoke(ch) ?: return original
            val next = originalButtonUnder(x-(delta.first*original.width).toInt(),
                y-(delta.second*original.height).toInt()) as? QWERTYButton ?: return original
            val letter = next.glideKeyCharOrNull() ?: return original
            if (letter in 'a'..'z') next else original
        }.getOrDefault(original)
    }

    private fun originalButtonUnder(x: Int, y: Int): View? {''')
after(q,'val avgWidth = if (widthCount > 0) widthSum / widthCount else 96f','''
        runCatching {
            val c = committedChar.lowercaseChar()
            val center = centers.firstOrNull { it.first == c }
            if (center != null && avgWidth > 0f)
                labSample?.invoke(c,(touchX-center.second)/avgWidth,
                    (touchY-center.third)/avgWidth)
        }''')
if abi == 'x86_64':
    # CI fixture only. Show the same screen keyboard on a fresh emulator.
    replace(ime,'keyboardOrder = preferences.keyboardOrder','keyboardOrder = listOf(KeyboardType.ROMAJI)')
    after(q,'super.onLayout(changed, left, top, right, top + base)','''
        post {
            if (isShown) for (child in getVisibleQwertyLetterViews()) {
                val letter = (child as? QWERTYButton)?.glideKeyCharOrNull() ?: continue
                val pos = IntArray(2)
                child.getLocationOnScreen(pos)
                android.util.Log.i("LabTestKey", "$letter ${pos[0]+child.width/2} ${pos[1]+child.height/2}")
            }
        }''')
