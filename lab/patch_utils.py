"""Strict, shared source patch helpers. A changed upstream anchor fails the build."""
from pathlib import Path


def replace(file: Path, old: str, new: str):
    source = file.read_text()
    count = source.count(old)
    if count != 1:
        raise RuntimeError(f"{file}: expected one anchor, got {count}: {old[:100]}")
    file.write_text(source.replace(old, new))


def after(file: Path, anchor: str, body: str):
    replace(file, anchor, anchor + "\n" + body)
