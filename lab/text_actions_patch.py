"""Add explicit local text actions to the existing isolated Gemma engine; no model bundled."""
from patch_utils import replace


def apply(package):
    actions = package / "gemma/GemmaBuiltInActions.kt"
    anchor = '        builtIn(\n            key = "image_extract_text",'
    # Allocate unique orders, preserving the five previously shipped keys.
    builtins = []
    for i in range(11):
        builtins.append(f"""        builtIn(
            key = lab.sumire.TextActions.key({i}),
            title = lab.sumire.TextActions.title({i}),
            modality = GemmaInputModality.TEXT,
            task = GemmaTaskKind.CUSTOM,
            output = GemmaOutputMode.MULTILINE_TEXT,
            prompt = lab.sumire.TextActions.instruction({i}),
            order = {40+i},
            now = now,
        ),
""")
    replace(actions, anchor, "".join(builtins) + anchor)
