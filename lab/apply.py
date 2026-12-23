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
for name in ['Words.java','EnglishIndex.java','Ranker.java','AdaptiveLexicon.java','CandidateInk.java','LabMetrics.kt','LocalPrediction.kt','PreferenceMemory.kt','Units.java','Live.java','CoreWorker.kt','Lab.kt','Detector.kt','LabActivity.kt']:
    copy(src/name,target)
q_module=root/'qwerty_keyboard/src/main/java/lab/sumire'
q_module.mkdir(parents=True,exist_ok=True)
copy(src/'VowelLayout.java',q_module)
adapter=package/'ime_service/adapters/SuggestionAdapter.kt'
replace(grad,'applicationId "com.kazumaproject.markdownhelperkeyboard"',
        'applicationId "com.kazumaproject.markdownhelperkeyboard.shimezii.lab"')
replace(grad,"include 'arm64-v8a', 'x86_64'",f"include '{abi}'")
replace(grad,'versionCode 990','versionCode = 1000 + (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInteger() * 3')
replace(grad,'versionName "1.7.199"','versionName "0.9.0-lab"')
manifest.write_text(manifest.read_text().replace('@string/app_name','Sumire Lab 0.9').replace('@string/title_activity_main','Sumire Lab 0.9'))
replace(manifest,'<activity-alias','''<activity android:name="lab.sumire.LabActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize"
            android:theme="@android:style/Theme.Material.Light.NoActionBar" />
        <activity-alias''')
replace(manifest,'android:targetActivity=".setting_activity.MainActivity"','android:targetActivity="lab.sumire.LabActivity"')
replace(main/'res/xml/method.xml','com.kazumaproject.markdownhelperkeyboard.setting_activity.MainActivity','lab.sumire.LabActivity')
replace(main/'res/xml/method.xml','@string/app_name','@string/lab_name')
(main/'res/values/lab.xml').write_text('<resources><string name="lab_name">Sumire Lab 0.9</string></resources>')

# Keep the upstream key listener, range handling and InputConnection writes.
after(ime,'private var romajiConverter: RomajiKanaConverter? = null','''
    private val labSession: lab.sumire.Lab by lazy { lab.sumire.Lab(this, ::labRewrite) { input ->
        if (labSafe() && inputString.value==input && currentCandidateStripInput==input &&
            !isHenkan.get() && stringInTail.get().isEmpty() && !isBunsetsuCursorMoveSessionActive()) {
            val updated=labCandidates(input,currentCandidateStripCandidates)
            if (updated!=currentCandidateStripCandidates) {
                currentCandidateStripFullCandidates=labCandidates(input,currentCandidateStripFullCandidates)
                currentCandidateStripCandidates=updated
                refreshCandidateStripContent()
            }
        }
    } }
    // Update only an active, unchanged, end-of-line Japanese composition.
    private fun labRewrite(expected:String,next:String):Boolean {
        if (!labSafe() || !isDefaultRomajiHenkanMap || isHenkan.get() ||
            currentInputModeForSession!=InputMode.ModeJapanese ||
            (qwertyMode.value!=TenKeyQWERTYMode.TenKeyQWERTYRomaji && qwertyMode.value!=TenKeyQWERTYMode.TenKeyQWERTY) ||
            stringInTail.get().isNotEmpty() || isBunsetsuCursorMoveSessionActive() ||
            !isInputViewShown || currentInputConnection==null) return false
        return _inputString.compareAndSet(expected,next)
    }
    private fun labSafe() = !isPrivateMode && !currentInputType.isPassword() &&
        !suppressSuggestions && dictionaryInputConnection == null && !learningPausedForSession

    private fun labCandidates(input: String, original: List<Candidate>): List<Candidate> =
        runCatching {
            if (!labSafe() || input != inputString.value || isHenkan.get() ||
                stringInTail.get().isNotEmpty() || isBunsetsuCursorMoveSessionActive() ||
                (qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTYRomaji &&
                 qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTY)) original
            else {
                labSession.setLearningAllowed(isLearningWriteEnabled())
                labSession.enrich(input, original)
            }
        }.getOrDefault(original)
''')
after(ime,'override fun onDestroy() {','        labSession.shutdown()')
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
after(ime,'''private fun configureQwertyView(
        qwertyView: QWERTYKeyboardView,
        mainView: MainLayoutBinding,
    ) {''','''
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
# Japanese-only letter permutation. Preserve physical symbol variations, number and English layers.
after(q,'    private var requestedGlideMode = false','''
    private val labPrefs by lazy { context.getSharedPreferences("lab01",0) }
    private var labRenderedProfile=0
    private fun labProfile():Int = if (romajiModeState.value && qwertyMode.value==QWERTYMode.Default) labRenderedProfile else 0
    fun refreshLabLayout(){
        if(qwertyMode.value==QWERTYMode.Default) attachDefaultKeyLabels()
    }
    private fun labLetter(c:Char?):Char? = c?.let { lab.sumire.VowelLayout.remap(it,labProfile()) }
''')
after(q,'    private fun attachDefaultKeyLabels() {','''
        labRenderedProfile=if(romajiModeState.value && labPrefs.getBoolean("enabled",true)) labPrefs.getInt("vowelLayout",0).coerceIn(0,2) else 0
''')
after(ime,'syncRuntimeInputPreferences()\n        mainLayoutBinding?.morseViewOrNull?.let(::configureMorseView)','        updateQwertyOnActiveSurface { refreshLabLayout() }')
replace(q,'''val buttons = if (romajiModeState.value) defaultQWERTYButtonsRoman else defaultQWERTYButtons
        for (i in buttons.indices) {
            buttons[i].text = chars[i].toString()''','''val buttons = if (romajiModeState.value) defaultQWERTYButtonsRoman else defaultQWERTYButtons
        for (i in buttons.indices) {
            buttons[i].text = labLetter(chars[i]).toString()''')
replace(q,'                tap = info.tap,\n                cap = info.capChar,','                tap = labLetter(info.tap),\n                cap = labLetter(info.capChar),')
# Do not mix touch learning from two layouts. Reuse normal geometry only.
# Keep candidate selection styling and normal palette. Only tint non-highlighted normal candidates.
after(adapter,'        holder.itemView.isPressed = isHighlighted','''
        if (allowYomi && !isHighlighted && !isFormula && floatingPanelWidth<=0 &&
            holder.itemView.context.getSharedPreferences("lab01",0).let {
                it.getBoolean("enabled",true) && it.getBoolean("candidateInk",true)
            }) {
            val kind=lab.sumire.CandidateInk.kind(suggestion.string,suggestion.type.toInt())
            val light=androidx.core.graphics.ColorUtils.calculateLuminance(holder.text.currentTextColor)>0.5
            val color=when(kind){
                1 -> if(light) 0xff90caf9.toInt() else 0xff075ca8.toInt()
                2 -> if(light) 0xffce93d8.toInt() else 0xff76258d.toInt()
                3 -> if(light) 0xffffcc80.toInt() else 0xff9a4a00.toInt()
                else -> null
            }
            color?.let { holder.text.setTextColor(it) }
        }
''')
# Only remap an alphabetic hit to a neighbouring letter. Symbols and geometry edits are untouched.
replace(q,'    private fun findButtonUnder(x: Int, y: Int): View? {','''
    var labSample: ((Char, Float, Float) -> Unit)? = null
    var labOffset: ((Char) -> Pair<Float,Float>?)? = null

    private fun findButtonUnder(x: Int, y: Int): View? {
        val original = originalButtonUnder(x,y) ?: return null
        if (!geometry.isDefault || labOffset == null || qwertyMode.value != QWERTYMode.Default || labProfile()!=0) return original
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
after(q,'override fun onTouchEvent(event: MotionEvent): Boolean {','''
        if (!isCursorMode && geometry.isDefault && qwertyMode.value == QWERTYMode.Default && labProfile()==0 &&
            (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) {
            runCatching {
                val x = event.getX(event.actionIndex)
                val y = event.getY(event.actionIndex)
                val key = originalButtonUnder(x.toInt(),y.toInt()) as? QWERTYButton
                val c = key?.glideKeyCharOrNull()
                if (key != null && c != null && c in 'a'..'z' && key.width>0 && key.height>0)
                    labSample?.invoke(c,(x-key.x)/key.width-0.5f,(y-key.y)/key.height-0.5f)
            }
        }''')
if abi == 'x86_64':
    after(target/'Lab.kt','                    if(!replaced)refresh(snapshot.first)','''                    if (snapshot.second=="software" && answer=="software") android.util.Log.i("LabTestKey","core-ok")''')
    after(target/'Lab.kt','selectionRaw=trace.takeIf { it.first==input }?.second.orEmpty()','''
        if (c.string=="software") android.util.Log.i("LabTestKey","learn-prepared raw="+selectionRaw)''')
    after(target/'Lab.kt','if(adaptiveOn())LocalPrediction.learn(context,pending.first,raw,pending.second,preceding)','''
            if (pending.second=="software") android.util.Log.i("LabTestKey","learn-accepted raw="+raw)''')
    after(target/'LocalPrediction.kt','status=if(loaded.isSuccess)"復元済み" else if(!file(app).baseFile.exists())"学習データなし" else "復元失敗"','''
                    android.util.Log.i("LabTestKey","model-load "+status)''')
    replace(target/'LocalPrediction.kt','}.onSuccess { if(token==generation)status="保存済み" }','''}.onSuccess {
                if(token==generation)status="保存済み"
                android.util.Log.i("LabTestKey","model-saved")
            }''')
    after(target/'Lab.kt','val personal=if(adaptiveOn() && canLearn) LocalPrediction.suggest(input,raw,previousWord,prefs.getBoolean("typo",true)) else emptyList()','''
        if (personal.contains("software") && (raw=="sof" || Words.normalize(input)=="そf")) android.util.Log.i("LabTestKey","adaptive-ok")''')
    after(target/'Lab.kt','        val snapshot=trace','''        android.util.Log.i("LabTestKey","fixture raw="+snapshot.second+" shown="+snapshot.first)''')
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

    after(ime,'customScreenCandidateResult.value = input to candidates\n        candidatePublishVersion++','''
        val strip = mainLayoutBinding?.suggestionRecyclerView
        strip?.postDelayed({
            val target = if (input=="みり") "mm" else if(input!="software" && currentCandidateStripCandidates.any { it.string=="software" }) "software" else "QWERTY"
            val index = suggestionAdapter?.suggestions?.indexOfFirst { it.string==target } ?: -1
            if (index >= 0) {
                val found=strip.findViewHolderForAdapterPosition(index)?.itemView
                if (found!=null && found.isShown) {
                    val pos=IntArray(2)
                    found.getLocationOnScreen(pos)
                    android.util.Log.i("LabTestKey","${when(target) { "mm" -> "unit"; "software" -> "predict"; else -> "candidate" }} ${pos[0]+found.width/2} ${pos[1]+found.height/2}")
                }
            }
        },350L)
''')
    after(target/'LabActivity.kt','contentDescription="Lab input"','''
            addTextChangedListener(object:android.text.TextWatcher{
                override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
                override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
                override fun afterTextChanged(s:android.text.Editable?) {
                    val stage=when(s.toString()){
                        "くわ" -> 1
                        "QWERTY" -> 2
                        "QWERTYあい" -> 3
                        else -> 0
                    }
                    android.util.Log.i("LabTestKey","stage $stage")
                }
            })
''')

replace(ime,'''private fun convertScreenQwerty(converter: RomajiKanaConverter, text: String): String =
        if (isDefaultRomajiHenkanMap) converter.convertQWERTYZenkaku(text)
        else customRomajiScreenConverter?.convert(text) ?: text''','''private fun convertScreenQwerty(converter: RomajiKanaConverter, text: String): String {
        if (!isDefaultRomajiHenkanMap) return customRomajiScreenConverter?.convert(text) ?: text
        val kana = converter.convertQWERTYZenkaku(text)
        return runCatching {
            if (labSafe() && stringInTail.get().isEmpty()) labSession.preview(text,kana) { source -> converter.convertQWERTYZenkaku(source) } else kana
        }.getOrDefault(kana)
    }''')

# A choice qualifies for learning only while the original click is executing and the editor accepts it.
replace(ime, "            processCandidate(\n                candidate = candidate,\n                insertString = insertString,\n                currentInputMode = currentInputMode,\n                position = position\n            )\n            setCursorLeftAfterCommitPair(candidate.string)", "            runCatching {\n                if (labSafe() && stringInTail.get().isEmpty() && currentInputMode == InputMode.ModeJapanese) {\n                    labSession.setLearningAllowed(isLearningWriteEnabled())\n                    labSession.prepareSelection(insertString,candidate)\n                }\n            }\n            try {\n                processCandidate(\n                    candidate = candidate,\n                    insertString = insertString,\n                    currentInputMode = currentInputMode,\n                    position = position\n                )\n            } finally { labSession.endSelection() }\n            setCursorLeftAfterCommitPair(candidate.string)")
after(ime,'val committed = connection.commitText(p0, p1)','''        runCatching {
            labSession.setLearningAllowed(labSafe() && isLearningWriteEnabled())
            labSession.committed(p0?.toString(),committed)
        }''')
