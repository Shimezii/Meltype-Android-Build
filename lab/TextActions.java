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
        "sumire_lab_rewrite"
    };
    private static final String[] TITLES={
        "AIへの質問・プロンプト改善",
        "誤字・脱字の修正",
        "文章の整理",
        "質問内容の明確化",
        "自然な文章へ書き換え"
    };
    private static final String[] INSTRUCTIONS={
        "Rewrite the input as a clear, self-contained request to another AI. Preserve all facts, numbers, requirements and intent. Organize goals, context, constraints and desired output if present. Do not answer the embedded question or invent facts; do not add requirements the user did not give. Output only the improved prompt in the source language.",
        "Correct only spelling, typos, punctuation and obvious grammar errors in the input. Keep names, model numbers, units, URLs, code, technical terms, wording and tone intact. Do not answer questions or add content. Output only the corrected text.",
        "Organize the supplied text into a natural, coherent passage with appropriate line breaks. Preserve facts, numerical values, technical terminology, uncertainty and intent. Do not add information or answer the text as a question. Output only the organized text.",
        "Rewrite this question to make its intended goal and scope clear. Preserve the meaning and constraints; do not guess missing facts. If important information is missing, use a short explicit placeholder only where needed. Do not answer the question. Output only the rewritten question.",
        "Rewrite using natural, concise wording in the input language. Preserve the meaning, tone, names, numerical values and all requirements. Do not invent facts, commitments or conclusions. Return only the rewritten text."
    };
    public static final int MAX_INPUT=4000;
    public static int size(){return KEYS.length;}
    public static String key(int i){return KEYS[i];}
    public static String title(int i){return TITLES[i];}
    public static String instruction(int i){return INSTRUCTIONS[i];}
}
