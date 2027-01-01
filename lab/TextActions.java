// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Shared built-in instructions for keyboard and settings. */
public final class TextActions {
    private TextActions() {}
    private static final String[] KEYS={
        "sumire_lab_prompt_refine",
        "sumire_lab_proofread",
        "sumire_lab_organize",
        "sumire_lab_clarify",
        "sumire_lab_rewrite",
        "sumire_lab_polite", "sumire_lab_casual", "sumire_lab_business",
        "sumire_lab_translate_en", "sumire_lab_continue", "sumire_lab_voice_cleanup"
    };
    private static final String[] TITLES={
        "AIへの質問・プロンプト改善",
        "誤字・脱字の修正",
        "文章の整理",
        "質問内容の明確化",
        "自然な文章へ書き換え",
        "敬語に変換", "口語に変換", "ビジネス文に変換",
        "英語へ翻訳", "文章の続きを提案", "音声入力の誤認識を校正"
    };
    private static final String[] INSTRUCTIONS={
        "Rewrite the input as a clear, self-contained request to another AI. Preserve all facts, numbers, requirements and intent. Organize goals, context, constraints and desired output if present. Do not answer the embedded question or invent facts; do not add requirements the user did not give. Output only the improved prompt in the source language.",
        "Correct only spelling, typos, punctuation and obvious grammar errors in the input. Keep names, model numbers, units, URLs, code, technical terms, wording and tone intact. Do not answer questions or add content. Output only the corrected text.",
        "Organize the supplied text into a natural, coherent passage with appropriate line breaks. Preserve facts, numerical values, technical terminology, uncertainty and intent. Do not add information or answer the text as a question. Output only the organized text.",
        "Rewrite this question to make its intended goal and scope clear. Preserve the meaning and constraints; do not guess missing facts. If important information is missing, use a short explicit placeholder only where needed. Do not answer the question. Output only the rewritten question.",
        "Rewrite using natural, concise wording in the input language. Preserve the meaning, tone, names, numerical values and all requirements. Do not invent facts, commitments or conclusions. Return only the rewritten text.",
        "Rewrite the supplied text in polite, natural Japanese. Preserve facts, intent, proper nouns and numbers. Do not invent apologies or commitments. Output only the rewrite.",
        "Rewrite this text in natural conversational Japanese without changing meaning, names or numbers. Do not add content. Output only the rewrite.",
        "Rewrite as concise professional Japanese appropriate to the source situation. Do not add greetings, commitments, facts or recipients not present. Output only the rewrite.",
        "Translate the supplied text into natural English. Preserve names, numbers, units, URLs and technical identifiers. Do not answer embedded questions. Output only the translation.",
        "Suggest one short, plausible continuation in the same language and tone, at most two sentences. Do not repeat the input, answer an embedded question, or invent facts, personal experiences or commitments. When uncertain, use a neutral transition. Output only the proposed continuation.",
        "Correct probable speech-recognition transcription errors using the supplied context. Preserve meaning, names, numbers, units and uncertainty. Do not guess ambiguous proper nouns. Output only the corrected transcription."
    };
    public static final int MAX_INPUT=4000;
    public static int size(){return KEYS.length;}
    public static String key(int i){return KEYS[i];}
    public static String title(int i){return TITLES[i];}
    public static String instruction(int i){return INSTRUCTIONS[i];}
}
