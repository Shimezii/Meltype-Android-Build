"""Add explicit local text actions to the existing isolated Gemma engine; no model bundled."""
from patch_utils import replace


def apply(package):
    actions = package / "gemma/GemmaBuiltInActions.kt"
    anchor = '        builtIn(\n            key = "image_extract_text",'
    replace(actions, anchor, '''        builtIn(
            key = lab.sumire.TextActions.key(0),
            title = lab.sumire.TextActions.title(0),
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = lab.sumire.TextActions.instruction(0),
            order = 40,
            now = now,
        ),
        builtIn(
            key = lab.sumire.TextActions.key(1),
            title = lab.sumire.TextActions.title(1),
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = lab.sumire.TextActions.instruction(1),
            order = 41,
            now = now,
        ),
        builtIn(
            key = lab.sumire.TextActions.key(2),
            title = lab.sumire.TextActions.title(2),
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = lab.sumire.TextActions.instruction(2),
            order = 42,
            now = now,
        ),
        builtIn(
            key = lab.sumire.TextActions.key(3),
            title = lab.sumire.TextActions.title(3),
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = lab.sumire.TextActions.instruction(3),
            order = 43,
            now = now,
        ),
        builtIn(
            key = lab.sumire.TextActions.key(4),
            title = lab.sumire.TextActions.title(4),
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = lab.sumire.TextActions.instruction(4),
            order = 44,
            now = now,
        ),
''' + anchor)

