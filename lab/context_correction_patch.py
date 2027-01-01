"""Feed dictionary-verified one-key QWERTY alternatives into upstream Nazuna's
joint noisy-channel scorer. Apply only to the pinned upstream revision."""
from patch_utils import replace


def apply(package):
    joint = package / "joint_ime"
    engine = package / "converter/engine/KanaKanjiEngine.kt"
    correction = package / "converter/candidate/ConversionCorrection.kt"
    ime = package / "ime_service/IMEService.kt"

    replace(correction, '    const val TAIL_PREDICTION = 4',
        '    const val TAIL_PREDICTION = 4\n    const val QWERTY_ROMAJI = 8')
    replace(joint / "CandidateReranker.kt", '    LAYER_B_NEURAL,',
        '    LAYER_B_NEURAL,\n    LAYER_B_QWERTY,')
    replace(joint / "JointCandidateFusion.kt",
        'if (input.sourceBucket == CandidatePoolBucket.LAYER_B_NEURAL) {',
        '''if (input.sourceBucket == CandidatePoolBucket.LAYER_B_NEURAL ||
            input.sourceBucket == CandidatePoolBucket.LAYER_B_QWERTY) {
            // Same conservative edit-channel guard; QWERTY priors are heuristic, not neural confidence.''')
    pool = joint / "JointCandidatePoolBuilder.kt"
    replace(pool, '''        maxTrieCharBudget: Int = Int.MAX_VALUE,
    ): List<RerankCandidateInput> {''',
        '''        maxTrieCharBudget: Int = Int.MAX_VALUE,
        labQwertyVerified: List<RerankCandidateInput> = emptyList(),
    ): List<RerankCandidateInput> {''')
    replace(pool, '''        val layerB = layerBVerified
            .filter { it.candidate.string.isNotBlank() }
            .take(maxPerBucket)''',
        '''        val layerB = (layerBVerified
            .filter { it.candidate.string.isNotBlank() }
            .map { fromLayerBVerified(rawInput, it) } +
            labQwertyVerified.filter {
                it.sourceBucket == CandidatePoolBucket.LAYER_B_QWERTY && it.candidate.string.isNotBlank()
            }).take(maxPerBucket)''')
    replace(pool, 'offer(fromLayerBVerified(rawInput, vc), enforceDiversity = true, bypassCharBudget = true)',
        'offer(vc, enforceDiversity = true, bypassCharBudget = true)')
    # Cheap exact-term check from the existing loaded LOUDS dictionary, no new dictionary
    # attachment, queries, learning or model initialization for speculative readings.
    replace(engine, '    private fun assignSystemDictionary(data: TripleDictionaryData) {',
        '''    internal fun labHasExactReading(reading: String): Boolean {
        if (!::systemPredictionDictionary.isInitialized || reading.length !in 2..16) return false
        val dictionary = systemPredictionDictionary
        return dictionary.yomiTrie.commonPrefixSearch(
            str = reading, succinctBitVector = dictionary.succinctBitVectorLBSYomi
        ).any { it == reading }
    }

    private fun assignSystemDictionary(data: TripleDictionaryData) {''')

    replace(ime, '    private suspend fun updateDisplayedCandidates(',
        '''    /**
     * QWERTY correction hypotheses are evaluated with the same dictionary and Nazuna
     * pool as clean conversions. Never run on a stale key trace or restricted editor.
     * No model is loaded by this helper; callers require the existing model to be ready.
     */
    private fun labContextSafe() = labSession.contextAccess() && !isPrivateMode &&
        !currentInputType.isPassword() && !suppressSuggestions &&
        dictionaryInputConnection == null && !learningPausedForSession

    private suspend fun labQwertyRerankInputs(
        insertString: String,
        original: List<Candidate>,
        token: CandidateRequestToken?,
    ): List<com.kazumaproject.markdownhelperkeyboard.joint_ime.RerankCandidateInput> {
        val raw = withContext(Dispatchers.Main.immediate) {
            if (!labContextSafe() || !isDefaultRomajiHenkanMap || isHenkan.get() ||
                currentInputModeForSession != InputMode.ModeJapanese ||
                (qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTYRomaji &&
                    !(qwertyMode.value == TenKeyQWERTYMode.TenKeyQWERTY && currentQwertyRomajiModeForSession)) ||
                stringInTail.get().isNotEmpty() ||
                !shouldApplyCandidateResult(insertString, token)) ""
            else labSession.contextCorrectionRaw(insertString)
        }
        if (raw.isEmpty() || original.isEmpty()) return emptyList()
        if (original.any {
                it.effectiveLength == insertString.length &&
                    KanaTypoUserProtection.isUserHardProtectedCandidate(it)
            }) return emptyList()
        val converter = romajiConverter ?: return emptyList()
        val engine = awaitKanaKanjiEngineOrNull() ?: return emptyList()
        val deadline = android.os.SystemClock.elapsedRealtime() + 30L
        return withContext(kanaKanjiConversionDispatcher) {
            val edits = lab.sumire.QwertyEdits.select(raw, insertString, { key ->
                // convertQWERTYZenkaku is pure with respect to the key-event buffer.
                val kana = converter.convertQWERTYZenkaku(key.map { (it.code + 0xFEE0).toChar() }.joinToString(""))
                if (kana.endsWith('ｎ')) kana.dropLast(1) + "ん" else kana
            }, { reading ->
                android.os.SystemClock.elapsedRealtime() < deadline && engine.labHasExactReading(reading)
            })
            val seen = original.mapTo(HashSet()) { it.string }
            val output = ArrayList<com.kazumaproject.markdownhelperkeyboard.joint_ime.RerankCandidateInput>(4)
            for (edit in edits) {
                if (output.size >= 4 || android.os.SystemClock.elapsedRealtime() >= deadline ||
                    !shouldApplyCandidateResult(insertString, token)) break
                val converted = withActiveKanaKanjiConversionSession(
                    engine = engine, isClosedResult = { it.isEmpty() },
                ) { session ->
                    session.queryViterbiNBestOnly(
                        input = edit.reading, n = 2,
                        enabledDictionaryCategories = enabledDictionaryCategories,
                        userDictionaryRepository = userDictionaryRepository,
                        learnRepository = null,
                        isOmissionSearchEnable = false,
                        enableTypoCorrectionJapaneseFlick = false,
                        beamWidth = minOf(conversionBeamWidth, 6),
                    )
                }?.second.orEmpty()
                if (!shouldApplyCandidateResult(insertString, token)) return@withContext emptyList()
                for (c in converted) {
                    if (output.size >= 4) break
                    if (c.effectiveLength != edit.reading.length || c.correctionMask != 0 ||
                        c.type.toInt() !in 1..4 || c.leftId == null || c.rightId == null ||
                        c.string.isBlank() || c.string == insertString || c.string.length > 48 ||
                        c.string.any { it.isISOControl() } || c.score !in -30000..50000 ||
                        !seen.add(c.string)) continue
                    val correction = Candidate(
                        string = c.string, type = CANDIDATE_TYPE_KANA_TYPO_CORRECTION,
                        length = insertString.length.toUByte(), fullLength = insertString.length,
                        score = c.score, yomi = edit.reading,
                        correctionMask = com.kazumaproject.markdownhelperkeyboard.converter.candidate.ConversionCorrection.QWERTY_ROMAJI,
                    )
                    output.add(com.kazumaproject.markdownhelperkeyboard.joint_ime.RerankCandidateInput(
                        candidate = correction, surface = c.string, reading = edit.reading,
                        viterbiCost = c.score + lab.sumire.QwertyEdits.viterbiOffset(edit.cost),
                        typoChannelCost = labSession.correctionChannelCost(raw,edit.reading,edit.cost),
                        predictedExtraChars = 0, isUserOrLearnedExact = false, isStandaloneUnigram = false,
                        sourceBucket = com.kazumaproject.markdownhelperkeyboard.joint_ime.CandidatePoolBucket.LAYER_B_QWERTY,
                    ))
                }
            }
            if (shouldApplyCandidateResult(insertString, token)) output else emptyList()
        }
    }

    private suspend fun updateDisplayedCandidates(''')
    replace(ime, '''            val activeChunkLattice = if (insertString.length >= ChunkLatticeExtractor.MIN_INPUT_LENGTH) {''',
        '''            val labStartNs = System.nanoTime()
            val labQwertyPool = if (hasEffectiveContext && lc.isNotBlank() && resolvedVerified.isEmpty()) {
                try {
                    withTimeoutOrNull(35L) {
                        labQwertyRerankInputs(insertString, baseDisplayedCandidates, token)
                    }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
            } else emptyList()
            if (!shouldApplyCandidateResult(insertString, token)) return null
            val labElapsedMs = (System.nanoTime() - labStartNs) / 1_000_000L
            val activeChunkLattice = if (insertString.length >= ChunkLatticeExtractor.MIN_INPUT_LENGTH) {''')
    replace(ime, 'CandidateReranker.INLINE_TIMEOUT_MS - inlineBeamResult.elapsedMs.toLong()',
        'CandidateReranker.INLINE_TIMEOUT_MS - inlineBeamResult.elapsedMs.toLong() - labElapsedMs')
    replace(ime, '''                maxTrieCharBudget = JointCandidatePoolBuilder.INLINE_TRIE_CHAR_BUDGET,
            )''', '''                maxTrieCharBudget = JointCandidatePoolBuilder.INLINE_TRIE_CHAR_BUDGET,
                labQwertyVerified = labQwertyPool,
            )''')
    # Explicit correction candidates must not be auto-applied by live conversion.
    replace(ime, '''        return if (utilityResult.hasCandidates) null else candidate''',
        '''        val labCorrection = ((candidate?.correctionMask ?: 0) and
            com.kazumaproject.markdownhelperkeyboard.converter.candidate.ConversionCorrection.QWERTY_ROMAJI) != 0
        return if (utilityResult.hasCandidates || labCorrection) null else candidate''')
    # The existing upstream Nazuna reads context without the Lab editor classification.
    # Keep the fork's documented no-surrounding-context policy for restricted editors.
    replace(ime, '''    private fun captureRerankerAnchorIfIdle() {
        if (rerankerAnchorContext != null) return''',
        '''    private fun captureRerankerAnchorIfIdle() {
        if (!labContextSafe()) return
        if (rerankerAnchorContext != null) return''')
    replace(ime, '''    private fun readRerankerContext(insertString: String): Pair<String, String> {
        rerankerAnchorContext?.let { return it }''',
        '''    private fun readRerankerContext(insertString: String): Pair<String, String> {
        if (!labContextSafe()) return "" to ""
        rerankerAnchorContext?.let { return if (labSession.fullAccess()) it else it.first to "" }''')

    replace(ime, """        val rightRaw = runCatching {
            ic.getTextAfterCursor(CandidateReranker.MAX_RIGHT_CONTEXT_CHARS + 8, 0)?.toString().orEmpty()""",
        """        val rightRaw = if (!labSession.fullAccess()) "" else runCatching {
            ic.getTextAfterCursor(CandidateReranker.MAX_RIGHT_CONTEXT_CHARS + 8, 0)?.toString().orEmpty()""")
    replace(ime, """        val rightRaw = if (ic != null) {
            runCatching {
                ic.getTextAfterCursor(
                    CandidateReranker.MAX_RIGHT_CONTEXT_CHARS + tailText.length + 8,""",
        """        val rightRaw = if (ic != null && labSession.fullAccess()) {
            runCatching {
                ic.getTextAfterCursor(
                    CandidateReranker.MAX_RIGHT_CONTEXT_CHARS + tailText.length + 8,""")
