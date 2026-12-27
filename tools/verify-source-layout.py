#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Check board source ownership and reproduce vendor build files in a scratch tree."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[4]
BOARD = "device/xiaomi/pudding"
COMMON = "device/xiaomi/sm8850-common"
PROJECTS = (
    BOARD, COMMON, "device/xiaomi/common", "device/cloyuri/sm8850-common",
    "vendor/xiaomi/pudding", "vendor/xiaomi/sm8850-common", "vendor/qcom/sm8850/system/perf",
    "hardware/qcom-caf", "hardware/xiaomi-telephony", "tools/extract-utils",
)


def inventory(base):
    for directory, folders, files in os.walk(base, followlinks=False):
        here = Path(directory)
        for name in list(folders):
            if name in (".git", "__pycache__"):
                folders.remove(name)
            elif (here / name).is_symlink():
                folders.remove(name)
                yield here / name
        for name in files:
            if name != ".git" and not name.endswith(".pyc"):
                yield here / name


def check_sources():
    inputs = json.loads((ROOT / BOARD / "dependencies.lock.json").read_text())["files"]
    managed = set(inputs)
    present = set()
    for project in PROJECTS:
        source = ROOT / project
        top = subprocess.check_output(["git", "-C", source, "rev-parse", "--show-toplevel"], text=True)
        if Path(top.strip()).resolve() != source:
            raise ValueError(f"Not a manifest checkout: {project}")
        tracked = subprocess.check_output(["git", "-C", source, "ls-files", "--cached", "-z"])
        managed.update(f"{project}/{os.fsdecode(name)}" for name in tracked.split(b"\0") if name)
        # Published source trees exclude vendor inputs listed in the project inventory.
        receipt = source / "CLOYURI_EXTERNAL.json"
        if receipt.is_file():
            for relative, item in json.loads(receipt.read_text()).items():
                path = source / relative
                if path.resolve() != path or not path.is_relative_to(source) or ".." in path.parts:
                    raise ValueError(f"Invalid external path: {path}")
                shared = str(path.relative_to(ROOT))
                if shared in inputs:
                    if item["sha256"] != inputs[shared]["sha256"]:
                        raise ValueError(f"Conflicting receipt: {shared}")
                else:
                    with path.open("rb") as stream:
                        if hashlib.file_digest(stream, "sha256").hexdigest() != item["sha256"]:
                            raise ValueError(f"Digest mismatch: {shared}")
                managed.add(shared)
        present.update(str(file.relative_to(ROOT)) for file in inventory(source))
    present.update(str(file.relative_to(ROOT)) for file in inventory(ROOT / "device/xiaomi/pudding-kernel-os4"))
    errors = [f"Missing: {path}" for path in sorted(managed - present)]
    errors.extend(f"Unrecorded: {path}" for path in sorted(present - managed))
    if errors:
        raise ValueError("\n".join(errors))
    print(f"Verified ownership for {len(present)} files and links in the board inputs")


def check_generated():
    # Makefile-only mode reads ELF headers and firmware hashes. All writes go to
    # throwaway module roots. Never regenerate in a working vendor repository.
    with tempfile.TemporaryDirectory(prefix="board-source-") as folder:
        stage = Path(folder)
        extract = stage / "tools/extract-utils"
        shutil.copytree(ROOT / "tools/extract-utils", extract, ignore=shutil.ignore_patterns(".git", "__pycache__"))
        env = dict(os.environ, PYTHONPATH=str(extract), PYTHONDONTWRITEBYTECODE="1")
        for module in (COMMON, BOARD):
            source = ROOT / module
            target = stage / module
            target.mkdir(parents=True)
            for pattern in ("*.py", "proprietary*.txt", "*-blob-rules.json"):
                for entry in source.glob(pattern):
                    shutil.copy2(entry, target / entry.name)
            vendor = Path("vendor/xiaomi") / target.name
            (stage / vendor).mkdir(parents=True)
            for name in ("proprietary", "radio"):
                if (ROOT / vendor / name).is_dir():
                    (stage / vendor / name).symlink_to(ROOT / vendor / name, target_is_directory=True)
            subprocess.run([sys.executable, "-B", target / "extract-files.py", "--regenerate_makefiles"],
                           env=env, cwd=stage, check=True)
            # First prove that common works without the board. Check it again
            # after the board has added its private callbacks.
            for vendor in sorted((stage / "vendor/xiaomi").iterdir()):
                for name in ("Android.mk", "Android.bp", "BoardConfigVendor.mk", f"{vendor.name}-vendor.mk"):
                    relative = (vendor / name).relative_to(stage)
                    if (stage / relative).read_bytes() != (ROOT / relative).read_bytes():
                        raise ValueError(f"Regeneration changed {relative} from {module}")
        print("Verified independent SM8850 extraction and reproducible board makefiles")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--generated", action="store_true", help="Also compare regenerated vendor files")
    args = parser.parse_args()
    check_sources()
    if args.generated:
        check_generated()


if __name__ == "__main__":
    main()
