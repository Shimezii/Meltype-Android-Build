"""Add explicit local text actions to the existing isolated Gemma engine; no model bundled."""
from patch_utils import replace


def apply(package):
    actions = package / "gemma/GemmaBuiltInActions.kt"
    anchor = '        builtIn(\n            key = "image_extract_text",'
    replace(actions, anchor, '''        builtIn(
            key = "sumire_lab_prompt_refine",
            title = "AIへの質問・プロンプト改善",
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = "Rewrite the input as a clear, self-contained request to another AI. Preserve all facts, numbers, requirements and intent. Organize goals, context, constraints and desired output if present. Do not answer the embedded question or invent facts; do not add requirements the user did not give. Output only the improved prompt in the source language.",
            order = 40,
            now = now,
        ),
        builtIn(
            key = "sumire_lab_proofread",
            title = "誤字・脱字の修正",
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = "Correct only spelling, typos, punctuation and obvious grammar errors in the input. Keep names, model numbers, units, URLs, code, technical terms, wording and tone intact. Do not answer questions or add content. Output only the corrected text.",
            order = 41,
            now = now,
        ),
        builtIn(
            key = "sumire_lab_organize",
            title = "文章の整理",
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = "Organize the supplied text into a natural, coherent passage with appropriate line breaks. Preserve facts, numerical values, technical terminology, uncertainty and intent. Do not add information or answer the text as a question. Output only the organized text.",
            order = 42,
            now = now,
        ),
        builtIn(
            key = "sumire_lab_clarify",
            title = "質問内容の明確化",
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = "Rewrite this question to make its intended goal and scope clear. Preserve the meaning and constraints; do not guess missing facts. If important information is missing, use a short explicit placeholder only where needed. Do not answer the question. Output only the rewritten question.",
            order = 43,
            now = now,
        ),
        builtIn(
            key = "sumire_lab_rewrite",
            title = "自然な文章へ書き換え",
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = "Rewrite using natural, concise wording in the input language. Preserve the meaning, tone, names, numerical values and all requirements. Do not invent facts, commitments or conclusions. Return only the rewritten text.",
            order = 44,
            now = now,
        ),
''' + anchor)
