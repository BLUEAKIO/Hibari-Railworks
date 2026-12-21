"""Resolve the file version for local checks and validate tags for release builds."""
import os
import re
import subprocess
from datetime import datetime, timedelta, timezone
from pathlib import Path


def parse_version(tag: str, minecraft_version: str) -> str:
    prefix = minecraft_version + "-"
    if tag.startswith(prefix):
        version = tag[len(prefix):].removeprefix("v")
    elif tag.startswith("v"):
        version = tag[1:]
    else:
        raise ValueError(f"Expected v<version> or a legacy {prefix} tag")
    if not re.fullmatch(
        r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?"
        r"(?:\+[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?", version
    ):
        raise ValueError("Release version must be major.minor.patch with an optional prerelease/build suffix")
    return version


ROOT = Path(__file__).resolve().parent.parent


def build_properties():
    return dict(line.split("=", 1) for line in
                (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
                if line and not line.startswith("#") and "=" in line)


def artifact_version(override=None):
    """Match Gradle's local label without selecting a stale jar from build/libs."""
    if override:
        return override
    if os.environ.get("GITHUB_ACTIONS") == "true" or not (ROOT / ".git").exists():
        properties = build_properties()
        if os.environ.get("RELEASE_TAG"):
            return parse_version(os.environ["RELEASE_TAG"], properties["minecraft_version"].strip())
        return properties["mod_version"].strip()
    seconds = subprocess.check_output(["git", "log", "-1", "--format=%ct", "HEAD"], cwd=ROOT)
    return datetime.fromtimestamp(int(seconds), timezone(timedelta(hours=8))).strftime("%Y%m%d-%H%M%S")


def main() -> None:
    properties = build_properties()
    version = parse_version(os.environ["RELEASE_TAG"], properties["minecraft_version"].strip())
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write(f"mod_version={version}\n")
    print("Validated release version: " + version)


if __name__ == "__main__":
    main()
