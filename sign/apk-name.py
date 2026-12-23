#!/usr/bin/env python3
"""Return a stable public filename based on the Android manifest's versionName."""
import re
import sys
from pathlib import Path

line = next((line for line in Path(sys.argv[1]).read_text().splitlines()
             if line.startswith("package: ")), "")
m = re.search(r"\bversionName='([0-9]+\.[0-9]+\.[0-9]+)-lab'", line)
if not m:
    raise SystemExit("Missing or invalid Sumire Lab versionName")
print(f"Sumire-Lab-{m.group(1)}.apk")
