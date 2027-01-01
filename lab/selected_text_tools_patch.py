"""Explicit selected-text character count and proofreading via upstream action sessions."""
from patch_utils import replace


def apply(package):
    selection = package / "ime_service/SelectionAction.kt"
    ime = package / "ime_service/IMEService.kt"
    adapter = package / "ime_service/adapters/SuggestionAdapter.kt"

    replace(selection, "    data object Translate : SelectionAction",
            """    data object Translate : SelectionAction
    data object LabCount : SelectionAction
    data object LabProofread : SelectionAction""")
    replace(selection, """    ): SelectionActionSession? = (localMacros + translationAndPrompts)""",
            """    ): SelectionActionSession? = (translationAndPrompts.filter {
        it.action == SelectionAction.LabCount || it.action == SelectionAction.LabProofread
    } + localMacros + translationAndPrompts.filterNot {
        it.action == SelectionAction.LabCount || it.action == SelectionAction.LabProofread
    })""")
    replace(ime, """    private fun handleSelectedTextSelection(selectedText: String) {""",
            """    private fun labTextToolsAllowed() = labSession.textToolsAllowed() && !isPrivateMode &&
        !currentInputType.isPassword() && !learningPausedForSession && dictionaryInputConnection == null

    private fun handleSelectedTextSelection(selectedText: String) {""")
    replace(ime, """        if (isTextMacroCandidateEnable || (
                AppVariantConfig.hasGemma &&""",
            """        if (labTextToolsAllowed() || isTextMacroCandidateEnable || (
                AppVariantConfig.hasGemma &&""")
    replace(ime, """        if (!isTextMacroCandidateEnable && !gemmaAvailable) {""",
            """        if (!labTextToolsAllowed() && !isTextMacroCandidateEnable && !gemmaAvailable) {""")
    replace(ime, """                val actions = buildList {
                    if (gemmaAvailable) {""",
            """                val actions = buildList {
                    if (labTextToolsAllowed() && selectedText.length <= lab.sumire.TextMeasure.MAX_SELECTION) {
                        add(SelectionAction.LabCount)
                        if (gemmaAvailable && selectedText.length <= lab.sumire.TextActions.MAX_INPUT &&
                            selectedText.isNotBlank()) add(SelectionAction.LabProofread)
                    }
                    if (gemmaAvailable) {""")
    replace(ime, """                is SelectionAction.TextMacro -> error("Text macros are built from repository rows")
                SelectionAction.Translate -> Candidate(""",
            """                is SelectionAction.TextMacro -> error("Text macros are built from repository rows")
                SelectionAction.LabCount -> Candidate(
                    string = "文字数",
                    type = GemmaTranslationManager.SELECTION_PROMPT_ACTION_CANDIDATE_TYPE.toByte(),
                    length = candidateLength,
                    score = Int.MAX_VALUE - index,
                    yomi = lab.sumire.TextMeasure.COUNT_ID,
                )
                SelectionAction.LabProofread -> Candidate(
                    string = "校正して置換",
                    type = GemmaTranslationManager.SELECTION_PROMPT_ACTION_CANDIDATE_TYPE.toByte(),
                    length = candidateLength,
                    score = Int.MAX_VALUE - index,
                    yomi = lab.sumire.TextMeasure.PROOFREAD_ID,
                )
                SelectionAction.Translate -> Candidate(""")
    replace(ime, """        when (val action = entry.action) {
            is SelectionAction.TextMacro -> executeTextMacro(action.id)""",
            """        if (entry.action == SelectionAction.LabCount || entry.action == SelectionAction.LabProofread) {
            if (!labTextToolsAllowed() || !editorTextSelected ||
                selectedEditorText != session.selectedText || inputString.value.isNotEmpty() ||
                stringInTail.get().isNotEmpty() ||
                currentInputConnection?.let { connection ->
                    runCatching { connection.getSelectedText(0)?.toString() == session.selectedText }
                        .getOrDefault(false)
                } != true) {
                clearSelectionActionSession(clearSuggestions = true)
                return true
            }
        }
        when (val action = entry.action) {
            SelectionAction.LabCount -> {
                if (session.selectedText.length <= lab.sumire.TextMeasure.MAX_SELECTION)
                    showToastMessage(lab.sumire.TextMeasure.summary(session.selectedText))
                else showToastMessage("選択範囲が大きすぎます。")
            }
            SelectionAction.LabProofread -> {
                if (!AppVariantConfig.hasGemma || !appPreference.enable_gemma_translation_preference ||
                    !gemmaTranslationManager.isTranslationAvailable() ||
                    session.selectedText.length > lab.sumire.TextActions.MAX_INPUT) {
                    showToastMessage("汎用AIモデルの有効化と選択範囲を確認してください。")
                    return true
                }
                executeSelectionAction(
                    actionLabel = "校正",
                    sourceText = session.selectedText,
                    emptyResultMessage = getString(R.string.candidate_gemma_prompt_empty),
                    failureMessage = "校正できませんでした。原文は変更していません。",
                    requireLabTextTools = true,
                ) { sourceText ->
                    val result = gemmaTranslationManager.runCustomPrompt(
                        text = sourceText,
                        promptTitle = lab.sumire.TextActions.title(1),
                        promptBody = lab.sumire.TextActions.instruction(1),
                    ).trim()
                    check(lab.sumire.TextMeasure.safeProofread(sourceText,result)) {
                        "数値やURLが変わる可能性があるため、置換を中止しました。"
                    }
                    result
                }
            }
            is SelectionAction.TextMacro -> executeTextMacro(action.id)""")
    # The existing mutation/revision guard is used, with an additional opt-in/privacy check
    # both when inference returns and immediately before the eventual editor write.
    replace(ime, """        failureMessage: String,
        transform: suspend (String) -> String
    ) {
        gemmaFloatingCoordinator?.suspendForForeground()
        cancelActiveCandidateTranslation()
        cancelActiveSelectionAction()""",
            """        failureMessage: String,
        requireLabTextTools: Boolean = false,
        transform: suspend (String) -> String
    ) {
        gemmaFloatingCoordinator?.suspendForForeground()
        cancelActiveCandidateTranslation()
        cancelActiveSelectionAction()""")
    replace(ime, """                    replaceSelectedTextWithActionResult(
                        originalText = sourceText,
                        transformedText = transformedText
                    )""",
            """                    if (requireLabTextTools && !labTextToolsAllowed()) return@withContext
                    replaceSelectedTextWithActionResult(
                        originalText = sourceText,
                        transformedText = transformedText,
                        requireLabTextTools = requireLabTextTools,
                    )""")
    replace(ime, """    private fun replaceSelectedTextWithActionResult(
        originalText: String,
        transformedText: String
    ) {""",
            """    private fun replaceSelectedTextWithActionResult(
        originalText: String,
        transformedText: String,
        requireLabTextTools: Boolean = false,
    ) {""")
    replace(ime, """                if (currentInputConnection !== inputConnection ||
                    !editorMutationRevision.isCurrent(expectedMutationRev) ||
                    horizontalCursorSelectionRevision.get() != expectedSelectionRev ||""",
            """                if ((requireLabTextTools && !labTextToolsAllowed()) ||
                    currentInputConnection !== inputConnection ||
                    !editorMutationRevision.isCurrent(expectedMutationRev) ||
                    horizontalCursorSelectionRevision.get() != expectedSelectionRev ||""")
    replace(adapter, """        holder.badgeText.text = when (suggestion.type) {
            GemmaTranslationManager.SELECTION_TRANSLATE_ACTION_CANDIDATE_TYPE.toByte() -> "訳" """.rstrip(),
            """        holder.badgeText.text = when {
            suggestion.yomi == lab.sumire.TextMeasure.COUNT_ID -> "字"
            suggestion.yomi == lab.sumire.TextMeasure.PROOFREAD_ID -> "AI"
            suggestion.type == GemmaTranslationManager.SELECTION_TRANSLATE_ACTION_CANDIDATE_TYPE.toByte() -> "訳" """.rstrip())
    # Only the branch in the newly changed when-expression, not other candidate type switches.
    replace(adapter, """            suggestion.type == GemmaTranslationManager.SELECTION_TRANSLATE_ACTION_CANDIDATE_TYPE.toByte() -> "訳"
            GemmaTranslationManager.SELECTION_PROMPT_ACTION_CANDIDATE_TYPE.toByte() -> "AI" """.rstrip(),
            """            suggestion.type == GemmaTranslationManager.SELECTION_TRANSLATE_ACTION_CANDIDATE_TYPE.toByte() -> "訳"
            suggestion.type == GemmaTranslationManager.SELECTION_PROMPT_ACTION_CANDIDATE_TYPE.toByte() -> "AI" """.rstrip())
