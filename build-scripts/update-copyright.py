#!/usr/bin/env python3
"""Add missing copyright headers to Java source files changed by this project.

The years of the present headers are kept up to date by the copyright-hook of
pre-commit (see .pre-commit-config.yaml).

Rules:
  - upstream file (ASF header) that was modified or repackaged: keep the ASF header
    and add a "Modifications Copyright <year> nbplugins contributors" block after it;
  - new file written from scratch: add the nbplugins Apache 2.0 header;
  - unmodified upstream files (including pure moves and fresh copies) stay untouched.

Usage (from the repository root):
    python3 build-scripts/update-copyright.py            # fix files changed since main
    python3 build-scripts/update-copyright.py --check    # report only, exit 1 if anything is missing
    python3 build-scripts/update-copyright.py FILE...    # treat FILEs as modified
"""

import datetime
import re
import subprocess
import sys
from pathlib import Path

YEAR = datetime.date.today().year
ASF_MARK = "Licensed to the Apache Software Foundation"
OWN_LINE = re.compile(r"Copyright \d{4}(?:-\d{4})? nbplugins contributors")

MODIFICATIONS = f"""/*
 * Modifications Copyright {YEAR} nbplugins contributors
 */
"""

FULL_HEADER = f"""/*
 * Copyright {YEAR} nbplugins contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
"""


def git(*args: str) -> str:
    return subprocess.run(["git", *args], capture_output=True, text=True, check=True).stdout


def base_commit() -> str:
    for ref in ("origin/main", "main"):
        try:
            return git("merge-base", ref, "HEAD").strip()
        except subprocess.CalledProcessError:
            continue
    sys.exit("No main branch found to compare with")


def changed_files() -> list[tuple[str, Path]]:
    """Return (status, path) for files changed since main; status is A, M or R<score>."""
    result = []
    for line in git("diff", "--name-status", "-M", base_commit()).splitlines():
        parts = line.split("\t")
        status, path = parts[0], Path(parts[-1])
        # files of the original code are so much alike that git takes a fresh copy
        # for a renamed removed one: a real move keeps the name of the file
        if status.startswith("R") and status != "R100" and Path(parts[1]).name != path.name:
            status = "A"
        result.append((status, path))
    for name in git("ls-files", "--others", "--exclude-standard").splitlines():
        result.append(("A", Path(name)))
    return result


def is_verbatim_upstream(path: Path) -> bool:
    """Whether the file is listed, with its current content, as an exact upstream copy."""
    listing = Path(__file__).with_name("upstream-verbatim.txt")
    entry = f"{git('hash-object', str(path)).strip()} {path.as_posix()}"
    return listing.is_file() and entry in listing.read_text(encoding="utf-8").splitlines()


def is_source(path: Path) -> bool:
    return (path.suffix == ".java" and "src" in path.parts
            and path.parts[0] != "submodules" and path.is_file())


def update(status: str, path: Path) -> str | None:
    """Return the new content of the file, or None if it needs no change."""
    text = path.read_text(encoding="utf-8")
    if status == "R100" or is_verbatim_upstream(path):
        return None
    if OWN_LINE.search(text):
        return None
    if ASF_MARK in text:
        # a plain addition is an unmodified import, unless it is a repackaged class
        if status == "A" and "io/github/nbplugins" not in path.as_posix():
            return None
        end = text.index("*/", text.index(ASF_MARK)) + 2
        return text[:end] + "\n" + MODIFICATIONS.rstrip("\n") + text[end:]
    if status == "A" and "Copyright" not in text:
        return FULL_HEADER + text
    return None


def main() -> None:
    args = sys.argv[1:]
    check = "--check" in args
    files = [a for a in args if a != "--check"]
    candidates = [("M", Path(f)) for f in files] if files else changed_files()
    count = 0
    for status, path in candidates:
        if not is_source(path):
            continue
        text = update(status, path)
        if text is None:
            continue
        count += 1
        if not check:
            path.write_text(text, encoding="utf-8")
        print(f"  {'needs header' if check else 'updated'}  {path}")
    print(f"{count} file(s) {'need a header' if check else 'updated'}.")
    sys.exit(1 if count else 0)


if __name__ == "__main__":
    main()
