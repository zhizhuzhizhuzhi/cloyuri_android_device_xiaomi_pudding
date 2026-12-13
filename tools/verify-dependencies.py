#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Verify external files without requiring an exact checkout of editable source."""

import hashlib
import json
from pathlib import Path
import sys


def main():
    root = Path(__file__).resolve().parents[4]
    lock = Path(__file__).resolve().parents[1] / "dependencies.lock.json"
    files = json.loads(lock.read_text())["files"]
    failures = []
    for name, expected in files.items():
        path = root / name
        try:
            if "symlink" in expected:
                valid = (path.is_symlink() and str(path.readlink()) == expected["symlink"]
                         and path.exists())
            else:
                with path.open("rb") as stream:
                    actual = hashlib.file_digest(stream, "sha256").hexdigest()
                valid = not path.is_symlink() and actual == expected["sha256"]
            if not valid:
                failures.append(name)
        except OSError:
            failures.append(name)
    if failures:
        print("Missing or changed external inputs", *failures, sep="\n", file=sys.stderr)
        return 1
    print(f"Verified {len(files)} external inputs")
    return 0


if __name__ == "__main__":
    sys.exit(main())
