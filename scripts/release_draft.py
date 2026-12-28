"""Plan a version bump and attach checked jars to a GitHub draft. Never publish it."""
import base64
import json
import os
import re
import subprocess
import sys
import tomllib
from pathlib import Path
from urllib.parse import quote
from zipfile import ZipFile

from release_version import ROOT, parse_version

REPO = "BLUEAKIO/Hibari-Railworks"
PREFIX = "HibariRail-MTRAddons"
LEGACY_PREFIX = "Hibari-Railworks"
MOD_ID = "hibarirail"
TARGETS = {
    "ymtr": ("1.20.1", "YMTR", "YMTR"),
    "mtr3": ("1.18.2", "MTR3", "MTR 3"),
    "mtr4": ("1.20.1", "MTR4", "MTR 4.0.5"),
    "mtr4_1204": ("1.20.4", "MTR4", "MTR 4.0.5"),
}
LOADERS = ("Fabric", "Forge")


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def api(path, *, data=None, upload=None, pages=False):
    """Only two writes are needed: create a draft and add a missing file by release ID."""
    cmd = ["gh", "api"]
    if upload:
        path = f"https://uploads.github.com/repos/{REPO}/{path}?name={quote(upload.name)}"
        cmd += ["--method", "POST", "--input", str(upload), "-H", "Content-Type: application/java-archive"]
    else:
        path = f"repos/{REPO}/{path}"
    if data:
        require(path.endswith("/releases") and data.get("draft") is True, "Only drafts may be created")
        cmd += ["--method", "POST", "--input", "-"]
    if pages:
        cmd += ["--paginate", "--slurp"]
    value = json.loads(subprocess.check_output([*cmd, path], input=json.dumps(data).encode() if data else None))
    return [item for page in value for item in page] if pages else value


def properties_at(sha):
    require(re.fullmatch(r"[0-9a-f]{40}", sha), "Invalid source revision")
    obj = api(f"contents/gradle.properties?ref={sha}")
    return base64.b64decode(obj["content"], validate=False).decode("utf-8")


def config(text):
    values = {}
    for line in text.splitlines():
        key, sep, value = line.partition("=")
        key = key.strip()
        if not key.startswith("mod_version_"):
            continue
        require(sep and key not in values, f"Invalid or repeated setting: {key}")
        values[key] = value.strip()
    if not values:  # Initial migration from the last Minecraft-prefixed release.
        return {"ymtr": "1.1.1"}
    values.setdefault("mod_version_mtr4", "")
    values.setdefault("mod_version_mtr4_1204", "")
    expected = {"mod_version_" + key for key in TARGETS}
    require(values.keys() == expected, f"Missing or unknown targets: {sorted(expected ^ values.keys())}")
    versions = {key: values["mod_version_" + key] for key in TARGETS if values["mod_version_" + key]}
    for version in versions.values():
        parse_version("v" + version, "1.20.1")
    return versions


def changed(previous, current):
    require(current, "Do not silently remove an existing download")
    targets = [key for key, value in current.items() if previous.get(key) != value]
    for key in targets:
        version = current[key]
        require(version not in previous.values(), "Use a fresh version for a new release")
    return targets


def release_base(version):
    return version.split("+", 1)[0].split("-", 1)[0]


def release_versions(versions):
    stable = set(versions.values())
    return {key: (release_base(version) if release_base(version) in stable else version)
            for key, version in versions.items()}


def version_groups(versions, targets):
    tags = release_versions(versions)
    selected = {tags[key] for key in targets}
    groups = {}
    for key in TARGETS:
        if key in versions and tags[key] in selected:
            groups.setdefault(tags[key], []).append(key)
    return groups


def make_spec(tag, version, sha, keys, versions, batch_tags, destination_info=None):
    return {"tag": tag, "version": version, "sha": sha, "versions": versions,
            "builds": [{"target": key, "version": versions[key], "sha": sha} for key in keys],
            "batch_tags": batch_tags, **(destination_info or {})}


def jar_name(key, loader, version):
    mc, branch, _ = TARGETS[key]
    return f"{PREFIX}-{loader}-{mc}-{version}-{branch}.jar"


def old_name(key, loader, version):
    if key == "ymtr":
        return f"{LEGACY_PREFIX}-{loader}-1.20.1-{version}.jar"
    if key == "mtr3":
        return f"{PREFIX}-{loader}-1.18.2-{version}-MTR.jar"
    return None


def available(release):
    return {a["name"] for a in release["assets"] if a["state"] == "uploaded" and a["size"] > 0}

def published_files(releases, key, version):
    mc = TARGETS[key][0]
    tags = ["v" + version]
    base = release_base(version)
    if base != version:
        tags.append("v" + base)
    tags += [f"{mc}-v{version}", f"{mc}-{version}"]
    for tag in tags:
        for release in releases:
            if release["draft"] or release["tag_name"] != tag:
                continue
            names = available(release)
            files = []
            for loader in LOADERS:
                name = jar_name(key, loader, version)
                files.append(name if name in names else old_name(key, loader, version))
            if set(files) <= names:
                return tag, files
    raise ValueError(f"Missing published Fabric/Forge pair: {key} {version}")


def notes(releases, tag, prerelease):
    published = (release for release in releases
                 if not release["draft"] and release.get("published_at") and release["tag_name"] != tag
                 and (prerelease or not release["prerelease"]))
    previous = max(published, key=lambda release: release["published_at"], default=None)
    rows = ["## 更新内容", "",
            "<!-- 仅保留有内容的分类。每条以 - 开头；通用项不标范围，仅标注本次实际发布的组合。 -->"]
    for title, example in (("新增", "【1.18.2、1.20.1】"), ("改进", ""), ("修复", "【1.20.1 / Forge】"), ("说明", "【MTR4】")):
        rows.extend(["", f"### {title}", "", f"<!-- - {example}… -->"])
    if previous:
        base = quote(previous["tag_name"], safe="")
        rows.extend(["", f"**Full Changelog**: https://github.com/{REPO}/compare/{base}...{quote(tag, safe='')}"])
    return "\n".join(rows) + "\n"


def matching_release(releases, tag):
    matches = [r for r in releases if r["tag_name"] == tag]
    require(len(matches) <= 1, f"Multiple releases for {tag}")
    return matches[0] if matches else None


def draft_source(release):
    target = release["target_commitish"]
    if target == "main":
        target = api("git/ref/heads/main")["object"]["sha"]
        require(target == os.environ["GITHUB_SHA"], "main moved; start a fresh build")
    require(re.fullmatch(r"[0-9a-f]{40}", target), "Expected a draft targeting main or a pinned commit")
    return target


def plan():
    sha = os.environ["GITHUB_SHA"]
    tag = os.environ.get("REPAIR_TAG", "")
    destination_info = {}
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
        if not tag:
            versions = config((ROOT / "gradle.properties").read_text(encoding="utf-8"))
            groups = version_groups(versions, list(versions))
            batch_tags = {key: "v" + group for group, keys in groups.items() for key in keys}
            return [make_spec("v" + group, group, sha, keys, versions, batch_tags)
                    for group, keys in groups.items()]
        version = parse_version(tag, "1.20.1")
        # A draft has a tag name but usually no Git ref. Pin its ID and state across the build.
        release = matching_release(api("releases?per_page=100", pages=True), tag)
        require(release, f"No draft or published release for {tag}")
        destination_info = {"release_id": release["id"], "draft": release["draft"]}
        if release["draft"]:
            sha = draft_source(release)
            refs = api("git/matching-refs/tags/" + quote(tag))
            require(not any(ref["ref"] == "refs/tags/" + tag for ref in refs), "Draft tag already exists")
        else:
            obj = api("git/ref/tags/" + quote(tag))["object"]
            if obj["type"] == "tag":
                obj = api("git/tags/" + obj["sha"])["object"]
            require(obj["type"] == "commit", "Expected a tag pointing to a commit")
            sha = obj["sha"]
        if tag.startswith("1.20.1-"):
            versions = {"ymtr": version}
        else:
            versions = config(properties_at(sha))
        tags = release_versions(versions)
        targets = [key for key in versions if tags[key] == version]
        require(targets, "No target matches this tag")
        batch_tags = {key: tag for key in targets}
        return [make_spec(tag, version, sha, targets, versions, batch_tags, destination_info)]
    else:
        require(os.environ["GITHUB_EVENT_NAME"] == "push" and not tag, "Unexpected event")
        previous = config(properties_at(os.environ["BEFORE"]))
        versions = config((ROOT / "gradle.properties").read_text(encoding="utf-8"))
        targets = changed(previous, versions)
        if not targets:
            return []
        groups = version_groups(versions, targets)
        batch_tags = {key: "v" + group for group, keys in groups.items() for key in keys}
        return [make_spec("v" + group, group, sha, keys, versions, batch_tags)
                for group, keys in groups.items()]


def verify_jar(path, loader, version):
    require(path.is_file() and not path.is_symlink(), f"Missing jar: {path}")
    with ZipFile(path) as jar:
        if loader == "Fabric":
            meta = json.loads(jar.read("fabric.mod.json"))
            identity = meta["id"], meta["version"]
        else:
            meta = tomllib.loads(jar.read("META-INF/mods.toml").decode("utf-8"))["mods"][0]
            identity = meta["modId"], meta["version"]
        require(identity == (MOD_ID, version), f"Wrong mod/version in {path}: {identity}")

def destination(spec):
    tag = spec["tag"]
    version = spec["version"]
    if "release_id" in spec:
        release = api(f'releases/{spec["release_id"]}')
        require(release["tag_name"] == tag and release["draft"] == spec["draft"],
                "Release changed after planning")
        return release

    releases = api("releases?per_page=100", pages=True)
    draft = matching_release(releases, tag)
    if draft:
        require(draft["draft"] and draft_source(draft) == spec["sha"],
                "This tag already belongs to a published release or another commit")
        return draft  # Never replace edited release notes, title or existing assets on retry.
    refs = api("git/matching-refs/tags/" + quote(tag))
    require(not any(ref["ref"] == "refs/tags/" + tag for ref in refs), "Tag already exists")
    for key, package in spec["versions"].items():
        if key not in spec["batch_tags"]:
            published_files(releases, key, package)
    prerelease = "-" in version.split("+")[0]
    return api("releases", data={
        "draft": True, "prerelease": prerelease, "name": tag, "tag_name": tag,
        "target_commitish": spec["sha"], "body": notes(releases, tag, prerelease),
    })


def attach(spec, directory):
    version = spec["version"]
    repair = not spec.get("draft", True)
    files = {}
    for row in spec["builds"]:
        row_version = row.get("version", version)
        for loader in LOADERS:
            name = jar_name(row["target"], loader, row_version)
            path = directory / name
            verify_jar(path, loader, row_version)
            files[name] = old_name(row["target"], loader, row_version)
    require(set(files) == {p.name for p in directory.iterdir()}, "Unexpected files in release staging")
    release = destination(spec)
    endpoint = f'releases/{release["id"]}'
    for name, legacy in files.items():
        current = api(endpoint)
        require(current["tag_name"] == spec["tag"] and current["draft"] != repair,
                "Release state changed during upload")
        if current["draft"]:
            require(draft_source(current) == spec["sha"], "Draft target changed during upload")
        present = available(current)
        if name in present or (repair and legacy in present):
            continue
        result = api(endpoint + "/assets", upload=directory / name)
        require(result["name"] == name and result["state"] == "uploaded" and
                result["size"] == (directory / name).stat().st_size, f"Incomplete upload: {name}")
    print(f'Release: {release["html_url"]}')


def main():
    require(os.environ["GITHUB_REPOSITORY"] == REPO and os.environ["GITHUB_REF"] == "refs/heads/main",
            "Run this workflow only on the official release branch")
    specs = plan()
    if sys.argv[1:] == ["plan"]:
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
            print("specs=" + json.dumps(specs, separators=(",", ":")), file=out)
        if not specs:
            print("No release version changed")
            return
        print(json.dumps(specs, ensure_ascii=False))
    elif sys.argv[1:] == ["attach"]:
        expected = json.loads(os.environ["BUILD_SPEC"])
        require(any(spec == expected for spec in specs), "Source changed after build")
        attach(expected, Path(os.environ["RUNNER_TEMP"]) / "release-jars")
    else:
        raise SystemExit("usage: release_draft.py plan|attach")


if __name__ == "__main__":
    main()
