"""Plan a version bump and attach checked jars to a GitHub draft. Never publish it."""
import base64
import hashlib
import json
import os
import re
import subprocess
import sys
import tomllib
from tempfile import TemporaryDirectory
from pathlib import Path
from urllib.parse import quote
from zipfile import ZipFile

from build_targets import TARGETS
from release_version import ROOT, parse_version

REPO = "BLUEAKIO/Hibari-Railworks"
PREFIX = "HibariRail-MTRAddons"
LEGACY_PREFIX = "Hibari-Railworks"
MOD_ID = "hibarirail"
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
    for key in ("mtr3_1171", "mtr3_1194", "mtr4", "mtr4_1204"):
        values.setdefault("mod_version_" + key, "")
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


def build_matrix(specs):
    return [{"spec": spec, **row} for spec in specs for row in spec["builds"]]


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
    return {item["name"] for item in release["assets"] if item["state"] == "uploaded" and item["size"] > 22}


def asset_index(release):
    return {asset['name']: asset for asset in release['assets']}


def checksum(path):
    with path.open('rb') as stream:
        return 'sha256:' + hashlib.file_digest(stream, 'sha256').hexdigest()


def download(asset, path):
    asset_id = asset['id']
    require(isinstance(asset_id, int) and asset_id > 0, 'Invalid asset ID')
    with path.open('wb') as stream:
        subprocess.run(['gh', 'api', '-H', 'Accept: application/octet-stream',
                        f'repos/{REPO}/releases/assets/{asset_id}'], stdout=stream, check=True)


def verify_asset(asset, loader, version, local=None):
    name = asset['name']
    size = asset['size']
    digest = asset.get('digest')
    require(asset['state'] == 'uploaded' and size > 22, f'Incomplete asset: {name}')
    if local is not None:
        require(size == local.stat().st_size, f'Asset size mismatch: {name}')
        if digest:
            require(digest == checksum(local), f'Asset checksum mismatch: {name}')
            return
    with TemporaryDirectory() as directory:
        path = Path(directory) / 'asset.jar'
        download(asset, path)
        require(path.stat().st_size == size, f'Incomplete download: {name}')
        actual = checksum(path)
        require(not digest or actual == digest, f'Asset checksum mismatch: {name}')
        require(local is None or actual == checksum(local), f'Asset content mismatch: {name}')
        verify_jar(path, loader, version)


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
            names = asset_index(release)
            files = []
            for loader in LOADERS:
                name = jar_name(key, loader, version)
                files.append(name if name in names else old_name(key, loader, version))
            if set(files) <= names.keys():
                for loader, filename in zip(LOADERS, files):
                    verify_asset(names[filename], loader, version)
                return tag, files
    raise ValueError(f"Missing published Fabric/Forge pair: {key} {version}")


def notes(releases, tag, prerelease):
    published = (release for release in releases
                 if not release["draft"] and release.get("published_at") and release["tag_name"] != tag
                 and (prerelease or not release["prerelease"]))
    previous = max(published, key=lambda release: release["published_at"], default=None)
    rows = ["## 更新内容", "",
            "<!-- 仅保留有内容的分类。每条以 - 开头；通用项不标范围，仅标注本次实际发布的组合。 -->"]
    for title, example in (("新增", "【1.17.1、1.19.4】"), ("改进", ""), ("修复", "【1.17.1 / Forge】"), ("说明", "【MTR4】")):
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


def check_draft_tag(tag, sha):
    refs = api("git/matching-refs/tags/" + quote(tag))
    for ref in refs:
        if ref["ref"] != "refs/tags/" + tag:
            continue
        obj = ref["object"]
        if obj["type"] == "tag":
            obj = api("git/tags/" + obj["sha"])["object"]
        require(obj["type"] == "commit" and obj["sha"] == sha, "Tag and draft targets differ")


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
            check_draft_tag(tag, sha)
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
        corrupt = jar.testzip()
        require(corrupt is None, f"Corrupt entry in {path}: {corrupt}")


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


def pin_release(spec, release_id):
    require(isinstance(release_id, int) and release_id > 0, "Invalid release ID")
    require(spec.get("release_id", release_id) == release_id, "Release ID changed after planning")
    return {"draft": True, **spec, "release_id": release_id}


def for_target(spec, target):
    rows = [row for row in spec["builds"] if row["target"] == target]
    require("release_id" in spec and len(rows) == 1, "Expected one target on a pinned release")
    return {**spec, "builds": rows}


def expected_files(spec):
    for row in spec["builds"]:
        key, version = row["target"], row["version"]
        for loader in LOADERS:
            yield jar_name(key, loader, version), loader, version, old_name(key, loader, version)


def uploaded_assets(spec):
    current = destination(spec)
    if current["draft"]:
        require(draft_source(current) == spec["sha"], "Draft target changed during upload")
        check_draft_tag(spec["tag"], spec["sha"])
    return asset_index(current)


def verify_uploaded(spec, directory=None):
    present = uploaded_assets(spec)
    missing = [name for name, _, _, legacy in expected_files(spec)
               if name not in present and not (not spec["draft"] and legacy in present)]
    require(not missing, f"Missing release assets after upload: {missing}")
    for name, loader, version, legacy in expected_files(spec):
        asset = present[name] if name in present else present[legacy]
        verify_asset(asset, loader, version, directory / name if directory else None)
    print(f'Verified {len(spec["builds"]) * len(LOADERS)} jars for {spec["tag"]}')


def attach(spec, directory):
    files = list(expected_files(spec))
    for name, loader, version, _ in files:
        verify_jar(directory / name, loader, version)
    require({row[0] for row in files} == {p.name for p in directory.iterdir()}, "Unexpected files in release staging")
    release = destination(spec)
    spec = pin_release(spec, release["id"])
    endpoint = f'releases/{release["id"]}'
    present = uploaded_assets(spec)
    pending = []
    for name, loader, version, legacy in files:
        existing = present.get(name)
        if not existing and not spec['draft']:
            existing = present.get(legacy)
        if existing:
            verify_asset(existing, loader, version, directory / name)
        else:
            pending.append((name, loader, version))
    for name, loader, version in pending:
        path = directory / name
        result = api(endpoint + '/assets', upload=path)
        require(result['name'] == name, f'Unexpected upload name: {name}')
        verify_asset(result, loader, version, path)
    verify_uploaded(spec, directory)
    print(f'Release: {release["html_url"]}')


def main():
    require(os.environ["GITHUB_REPOSITORY"] == REPO and os.environ["GITHUB_REF"] == "refs/heads/main",
            "Run this workflow only on the official release branch")
    specs = plan()
    if sys.argv[1:] in (["plan"], ["prepare"]):
        if sys.argv[1] == "prepare":
            specs = [pin_release(spec, destination(spec)["id"]) for spec in specs]
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
            print("specs=" + json.dumps(specs, separators=(",", ":")), file=out)
            print("builds=" + json.dumps(build_matrix(specs), separators=(",", ":")), file=out)
        if not specs:
            print("No release version changed")
            return
        print(json.dumps(specs, ensure_ascii=False))
    elif sys.argv[1:] in (["attach"], ["verify"]):
        expected = json.loads(os.environ["BUILD_SPEC"])
        require(any(pin_release(spec, expected["release_id"]) == expected for spec in specs),
                "Source changed after planning")
        if sys.argv[1] == "attach":
            attach(for_target(expected, os.environ["TARGET"]), Path(os.environ["RUNNER_TEMP"]) / "release-jars")
        else:
            verify_uploaded(expected)
    else:
        raise SystemExit("usage: release_draft.py plan|prepare|attach|verify")


if __name__ == "__main__":
    main()
