"""Replay reviewed public portions of new KR commits into an isolated Hibari preview.

Run from any directory: python scripts/sync-kr-history.py --output ../Hibari-sync-preview
Rules in kr-history-sync-rules.json are explicit review gates. This script never
pushes or rewrites either main branch. Its output must be reviewed before use.
"""

from __future__ import annotations

import argparse
import fnmatch
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile


HOME = Path(__file__).resolve().parent.parent
RULES_FILE = Path(__file__).with_name("kr-history-sync-rules.json")
SENSITIVE_MESSAGE = re.compile(r"hoshino|线路色|line.?color|标志方块|非公开", re.I)
FORBIDDEN_JAVA = (b"KrHoshinoPsd", b"registerLineSet(", b'register("line_', b"kr_minecraft_line_color")
BINARY_SUFFIXES = {".png", ".jpg", ".jpeg", ".webp", ".gif", ".jar", ".ttf", ".otf", ".ogg", ".wav", ".mp3", ".zip"}
TEXT_RESOURCE_SUFFIXES = {".json", ".mcmeta", ".lang", ".txt", ".properties"}


class SyncError(RuntimeError):
    pass


def git(repo: Path, *args: str) -> bytes:
    result = subprocess.run(["git", "-C", str(repo), *args], capture_output=True)
    if result.returncode:
        raise SyncError(f"git {' '.join(args)}: {result.stderr.decode('utf-8', 'replace')}")
    return result.stdout


def sha(repo: Path, ref: str) -> str:
    return git(repo, "rev-parse", "--verify", f"{ref}^{{commit}}").decode().strip()


def is_ancestor(repo: Path, old: str, new: str) -> bool:
    return subprocess.run(["git", "-C", str(repo), "merge-base", "--is-ancestor", old, new], capture_output=True).returncode == 0


def paths(repo: Path, ref: str) -> set[str]:
    return {x.decode("utf-8", "surrogateescape") for x in git(repo, "ls-tree", "-r", "-z", "--name-only", ref).split(b"\0") if x}


def map_path(path: str) -> str:
    path = path.replace("/assets/kivotosrailway/", "/assets/hibarirail/")
    path = path.replace("/data/kivotosrailway/", "/data/hibarirail/")
    if path.startswith("src/main/resources/"):
        path = path.replace("kivotosrailway.mixins.json", "hibarirail.mixins.json")
    return path


def blob(repo: Path, ref: str, path: str) -> bytes | None:
    result = subprocess.run(["git", "-C", str(repo), "show", f"{ref}:{path}"], capture_output=True)
    return result.stdout if result.returncode == 0 else None


def translate(path: str, data: bytes | None) -> bytes | None:
    if data is None or b"\0" in data:
        return data
    if (path.startswith(("src/main/resources/assets/", "src/main/resources/data/")) and Path(path).suffix.lower() in TEXT_RESOURCE_SUFFIXES) or path in {
        "src/main/resources/fabric.mod.json",
        "src/main/resources/kivotosrailway.mixins.json",
        "src/main/resources/kivotosrailway.client.mixins.json",
    }:
        return data.replace(b"kivotosrailway", b"hibarirail")
    return data


def merge(ours: bytes | None, base: bytes | None, theirs: bytes | None) -> bytes | None:
    if ours == theirs or theirs == base:
        return ours
    if ours == base:
        return theirs
    if ours is None or base is None or theirs is None:
        raise SyncError("add/delete conflict")
    if any(b"\0" in value for value in (ours, base, theirs)):
        raise SyncError("binary conflict")
    with tempfile.TemporaryDirectory(prefix="hibari-merge-") as folder:
        files = [Path(folder) / name for name in ("ours", "base", "theirs")]
        for file, value in zip(files, (ours, base, theirs)):
            file.write_bytes(value)
        result = subprocess.run(["git", "merge-file", "-p", *(str(file) for file in files)], capture_output=True)
        if result.returncode:
            raise SyncError("three-way merge conflict")
        return result.stdout


def details(repo: Path, ref: str) -> tuple[str, str, str, str]:
    raw = git(repo, "log", "-1", "--format=%an%x00%ae%x00%aI%x00%B", ref)
    name, email, date, message = raw.decode("utf-8", "replace").split("\0", 3)
    return name, email, date, message.strip()


def destination(root: Path, relative: str) -> Path:
    result = (root / relative).resolve()
    if not result.is_relative_to(root.resolve()):
        raise SyncError(f"Path escapes preview: {relative}")
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--kr-repo", type=Path, default=HOME.parent / "KR-Mod")
    parser.add_argument("--output", type=Path, default=HOME.parent / "Hibari-sync-preview")
    args = parser.parse_args()
    kr, output = args.kr_repo.resolve(), args.output.resolve()
    if output.exists():
        raise SyncError(f"Output already exists: {output}")
    if output.is_relative_to(kr) or output.is_relative_to(HOME):
        raise SyncError("Output must be outside both source repositories")
    rules = json.loads(RULES_FILE.read_text(encoding="utf-8"))
    kr_base, hibari_base = rules["baseline_kr"], rules["baseline_hibari"]
    kr_head, hibari_head = sha(kr, "refs/heads/1.20.1"), sha(HOME, "refs/heads/1.20.1")
    if sha(kr, kr_base) != kr_base or not is_ancestor(kr, kr_base, kr_head):
        raise SyncError("KR baseline missing or not on 1.20.1")
    if sha(HOME, hibari_base) != hibari_base or not is_ancestor(HOME, hibari_base, hibari_head):
        raise SyncError("Hibari baseline missing or not on 1.20.1")
    history = git(HOME, "log", "--format=%B", "refs/heads/1.20.1").decode("utf-8", "replace")
    markers = re.findall(r"(?m)^Source-KR-Commit: ([0-9a-f]{40})$", history)
    start = markers[0] if markers else kr_base
    if not is_ancestor(kr, start, kr_head):
        raise SyncError(f"Last synced KR commit is no longer on KR 1.20.1: {start}")
    commits = git(kr, "rev-list", "--reverse", f"{start}..{kr_head}").decode().splitlines()
    print(f"KR {start[:12]} -> {kr_head[:12]}: {len(commits)} commits; Hibari {hibari_head[:12]}")
    if not commits:
        print("No new KR commits. No files or branches changed.")
        return 0

    kr_base_paths, hibari_base_paths = paths(kr, kr_base), paths(HOME, hibari_base)
    plan = []
    report = ["# KR to Hibari review", "", f"KR: {start}..{kr_head}", f"Hibari base: {hibari_head}", ""]
    previous = start
    for commit in commits:
        parents = git(kr, "rev-list", "--parents", "-n", "1", commit).decode().split()[1:]
        if parents != [previous]:
            raise SyncError(f"Nonlinear history at {commit}; review the merge before replay")
        changed = [x.decode("utf-8", "surrogateescape") for x in git(kr, "diff", "--name-only", "--no-renames", "-z", previous, commit).split(b"\0") if x]
        keep, omit = [], []
        for path in changed:
            target = map_path(path)
            if path in kr_base_paths:
                (keep if target in hibari_base_paths else omit).append(path)
            elif any(fnmatch.fnmatchcase(path, pattern) for pattern in rules["excluded_new_paths"]):
                omit.append(path)
            elif path in rules["allowed_new_paths"] and rules["allowed_new_paths"][path].strip():
                keep.append(path)
            else:
                raise SyncError(f"Unclassified new path {path} in {commit}; add a reviewed allow or exclusion rule")
        original = details(kr, commit)[3]
        if keep and omit and not rules["approved_mixed_commits"].get(commit, "").strip():
            raise SyncError(f"Mixed public/excluded commit {commit}; review paths and provide approved_mixed_commits message. Keep: {keep}; omit: {omit}")
        if keep and SENSITIVE_MESSAGE.search(original) and not (rules["approved_messages"].get(commit, "").strip() or rules["approved_mixed_commits"].get(commit, "").strip()):
            raise SyncError(f"Sensitive source message in {commit}; provide an approved_messages replacement")
        if keep and any(p in ("LICENSE", "THIRD_PARTY_NOTICES.md") or p.startswith("LICENSES/") for p in keep) and not rules["approved_legal_commits"].get(commit, "").strip():
            raise SyncError(f"License or notices changed in {commit}; add a reason to approved_legal_commits")
        binary = [p for p in keep if Path(p).suffix.lower() in BINARY_SUFFIXES or b"\0" in (blob(kr, commit, p) or b"")]
        if binary and not rules["approved_binary_commits"].get(commit, "").strip():
            raise SyncError(f"Binary assets changed in {commit}; review origin/license and add a reason to approved_binary_commits: {binary}")
        message = rules["approved_mixed_commits"].get(commit) or rules["approved_messages"].get(commit) or original
        if keep and not message.strip():
            raise SyncError(f"Empty reviewed commit message for {commit}")
        report += [f"## {commit} {original.splitlines()[0]}", "", f"Keep: {len(keep)}; omit: {len(omit)}", ""]
        report += [f"- keep {p}" for p in keep] + [f"- omit {p}" for p in omit] + [""]
        plan.append((commit, previous, keep, message))
        previous = commit

    git(HOME, "clone", "--no-hardlinks", "--branch", "1.20.1", str(HOME), str(output))
    git(output, "switch", "-c", f"preview/kr-sync-{kr_head[:12]}")
    report_file = output.parent / (output.name + ".review.md")
    for commit, parent, keep, message in plan:
        staged = []
        for source_path in keep:
            target_path = map_path(source_path)
            file = destination(output, target_path)
            base = translate(source_path, blob(kr, parent, source_path))
            theirs = translate(source_path, blob(kr, commit, source_path))
            # Read Git blobs, not the checkout: Windows autocrlf can make the
            # working bytes differ from identical source/target Git objects.
            ours = blob(output, "HEAD", target_path)
            try:
                merged = merge(ours, base, theirs)
            except SyncError as error:
                report_file.write_text("\n".join(report) + "\n", encoding="utf-8")
                raise SyncError(f"{commit} {source_path}: {error}; preview left at last completed commit: {output}") from error
            if target_path.endswith(".java") and merged is not None:
                if any(token in merged and (ours is None or token not in ours) for token in FORBIDDEN_JAVA):
                    raise SyncError(f"Excluded Java feature would enter {target_path} from {commit}")
                if b'"kivotosrailway"' in merged and (ours is None or b'"kivotosrailway"' not in ours):
                    raise SyncError(f"Old mod ID would enter {target_path} from {commit}")
            if merged == ours:
                continue
            if merged is None:
                file.unlink(missing_ok=True)
            else:
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_bytes(merged)
            staged.append(target_path)
        if not staged:
            continue
        git(output, "add", "--", *staged)
        if not git(output, "diff", "--cached", "--name-only").strip():
            continue
        name, email, date, _ = details(kr, commit)
        env = os.environ.copy()
        env.update({"GIT_AUTHOR_NAME": name, "GIT_AUTHOR_EMAIL": email, "GIT_AUTHOR_DATE": date})
        text = message.rstrip() + f"\n\nSource-KR-Commit: {commit}\n"
        result = subprocess.run(["git", "-C", str(output), "commit", "-F", "-"], input=text.encode(), capture_output=True, env=env)
        if result.returncode:
            raise SyncError(f"Could not commit {commit}: {result.stderr.decode('utf-8', 'replace')}")
        report += [f"Hibari commit: {sha(output, 'HEAD')}", ""]
    report_file.write_text("\n".join(report) + "\n", encoding="utf-8")
    print(f"Preview: {output} at {sha(output, 'HEAD')}")
    print(f"Review report: {report_file}")
    print("No remote branch changed. Review the full diff and messages before publishing.")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (SyncError, OSError, ValueError, KeyError) as error:
        print(f"Sync stopped: {error}", file=sys.stderr)
        sys.exit(1)
