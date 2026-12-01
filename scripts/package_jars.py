#!/usr/bin/env python3
"""Package identical Minecraft builds together with an explicit version allowlist."""

import argparse
from hashlib import sha256
from itertools import groupby
import json
from pathlib import Path
import re
import shutil
import tempfile
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]
METADATA = "fabric.mod.json"
MANIFEST = "META-INF/MANIFEST.MF"
PREFIX = "sast_login-mc"


def minecraft_version_key(version):
    return tuple(map(int, version.split(".")))


def payload_key(path, minecraft_version, mod_version):
    with ZipFile(path) as jar:
        metadata = json.loads(jar.read(METADATA))
        if (metadata["id"], metadata["version"], metadata["depends"]["minecraft"]) != (
            "sast_login", mod_version, minecraft_version
        ):
            raise ValueError(f"{path} has unexpected Fabric metadata")
        metadata["depends"].pop("minecraft")
        metadata["description"] = metadata["description"].replace(f"（MC {minecraft_version} ", "（MC ${minecraft_version} ", 1)
        files = {METADATA: sha256(json.dumps(metadata, sort_keys=True).encode()).digest()}
        license_name = f"LICENSE_{PREFIX}{minecraft_version}"
        for member in jar.infolist():
            if member.is_dir() or member.filename == METADATA:
                continue
            contents = jar.read(member)
            name = member.filename
            if name == MANIFEST:
                # Loom records the representative's compile target in the manifest.
                contents = re.sub(rb"(?m)^Fabric-Minecraft-Version: [^\r\n]*\r?\n", b"", contents)
            if name == license_name:
                name = "LICENSE"
            files[name] = sha256(contents).digest()
    return tuple(sorted(files.items()))


def write_group(source, target, versions):
    if len(versions) == 1:
        shutil.copyfile(source, target)
        return
    with ZipFile(source) as original, ZipFile(target, "w") as combined:
        for member in original.infolist():
            contents = original.read(member)
            if member.filename == METADATA:
                metadata = json.loads(contents)
                metadata["depends"]["minecraft"] = versions
                metadata["description"] = metadata["description"].replace(
                    f"（MC {versions[0]} ", f"（MC {versions[0]}–{versions[-1]} ", 1
                )
                contents = (json.dumps(metadata, ensure_ascii=False, indent=2) + "\n").encode()
            combined.writestr(member, contents)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mod_version", nargs="?", help="defaults to mod_version from gradle.properties")
    mod_version = parser.parse_args().mod_version or next(
        line.split("=", 1)[1].strip() for line in (ROOT / "gradle.properties").read_text().splitlines()
        if line.startswith("mod_version=")
    )
    versions = sorted(
        json.loads((ROOT / "gradle/minecraft-versions.json").read_text(encoding="utf-8")),
        key=minecraft_version_key,
    )
    if not versions:
        raise ValueError("No configured Minecraft versions")
    input_dir = ROOT / "build" / "libs"
    output_dir = ROOT / "build" / "distributions"
    builds = []
    for version in versions:
        jar = input_dir / f"{PREFIX}{version}-{mod_version}.jar"
        builds.append((version, jar, payload_key(jar, version, mod_version)))

    # Keep filenames accurate when an identical build reappears after a different build.
    groups = [list(group) for _, group in groupby(builds, key=lambda build: build[2])]

    output_dir.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output_dir) as staging:
        for group in groups:
            supported = [version for version, _, _ in group]
            first, representative, _ = group[0]
            label = first if len(group) == 1 else f"{first}-to-{supported[-1]}"
            filename = f"{PREFIX}{label}-{mod_version}.jar"
            write_group(representative, Path(staging) / filename, supported)
            print(f"{filename} supports {', '.join(supported)}")

        staged = {path.name: path for path in Path(staging).glob("*.jar")}
        for filename, path in staged.items():
            path.replace(output_dir / filename)
        for stale in output_dir.glob(f"{PREFIX}*.jar"):
            if stale.name not in staged:
                stale.unlink()

    print(f"Packaged {len(versions)} Minecraft versions into {len(groups)} JARs in {output_dir}")


if __name__ == "__main__":
    main()
