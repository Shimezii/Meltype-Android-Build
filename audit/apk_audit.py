"""Read-only APK audit. No APK modification or signature bypass."""
import argparse
import hashlib
import json
import re
import subprocess
import zipfile
from collections import defaultdict
from pathlib import Path


LEGACY = re.compile(
    r"assets/(english/(reading\.dat\.zip|word\.dat|token\.dat\.zip)|"
    r"system/(tango|yomi|token)\.dat\.zip|connectionId\.dat\.zip|pos_table\.dat|"
    r"(single_kanji|emoji|emoticon|symbol|reading_correction|kotowaza)/[^/]+\.dat|"
    r"categories/.+\.dat\.zip|english_reading/[^/]+\.dat\.zip)"
)


def bucket(path):
    if path.startswith("assets/"):
        return "/".join(path.split("/")[:2])
    if path.endswith(".dex"):
        return "DEX"
    return path.split("/")[0] if "/" in path else "Other"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def check_content(blob, expected, name):
    if len(blob) != expected["bytes"] or sha(blob) != expected["sha256"]:
        raise ValueError(f"Content mismatch: {name}")


def audit(apk, baseline, compact):
    with zipfile.ZipFile(apk) as z:
        names = set(z.namelist())
        if len(names) != len(z.infolist()):
            raise ValueError("Duplicate ZIP paths")
        bad = z.testzip()
        if bad:
            raise ValueError(f"Bad ZIP integrity: {bad}")
        groups = defaultdict(lambda: {"compressed_bytes": 0, "raw_bytes": 0, "files": 0})
        for i in z.infolist():
            g = groups[bucket(i.filename)]
            g["compressed_bytes"] += i.compress_size
            g["raw_bytes"] += i.file_size
            g["files"] += 1
        legacy = sorted(n for n in names if LEGACY.fullmatch(n))
        checked = []
        if compact:
            if legacy:
                raise ValueError(f"Legacy duplicated dictionaries still present: {legacy[:5]}")
            manifest = json.loads(z.read("assets/dictionary-assets.json"))
            expected = baseline["runtime_dictionaries"]
            if manifest["version"] != 1 or set(manifest["assets"]) != set(expected):
                raise ValueError("Unexpected compact dictionary manifest")
            for path, record in manifest["assets"].items():
                if record.get("compression") != "zstd" or "assets/" + path in names:
                    raise ValueError(f"Unexpected compression or duplicate: {path}")
                if record["size"] != expected[path]["bytes"] or record["sha256"] != expected[path]["sha256"]:
                    raise ValueError(f"Dictionary manifest changed vs verified baseline: {path}")
                packed = z.read("assets/" + path + ".zst")
                data = subprocess.run(["zstd", "-d", "-c"], input=packed, stdout=subprocess.PIPE, check=True).stdout
                check_content(data, expected[path], path)
                checked.append(path)
            for path, expected_asset in baseline["retained_assets"].items():
                check_content(z.read(path), expected_asset, path)
                checked.append(path)
            if not any(n.startswith("lib/") and "libzstd-jni" in n for n in names):
                raise ValueError("Zstandard JNI runtime missing")
        size = apk.stat().st_size
        return {
            "apk_bytes": size, "baseline_bytes": baseline["apk_bytes"],
            "saving_bytes": baseline["apk_bytes"] - size, "zip_entries": len(names),
            "legacy_entries": len(legacy), "verified_assets": checked,
            "groups": dict(sorted(groups.items(), key=lambda item: -item[1]["compressed_bytes"])),
        }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--baseline", required=True, type=Path)
    parser.add_argument("--compact", action="store_true")
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    report = audit(args.apk, json.loads(args.baseline.read_text()), args.compact)
    args.output.write_text(json.dumps(report, indent=2) + "\n")
    print(f"APK: {report['apk_bytes']:,} bytes; baseline: {report['baseline_bytes']:,}; difference: {report['saving_bytes']:,}")
    print(f"ZIP entries: {report['zip_entries']}; legacy entries: {report['legacy_entries']}; verified content: {len(report['verified_assets'])}")
    for group, values in report["groups"].items():
        print(f"{group:45} {values['compressed_bytes'] / 2**20:8.2f} MiB")


if __name__ == "__main__":
    main()
