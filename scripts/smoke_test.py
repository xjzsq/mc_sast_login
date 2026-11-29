#!/usr/bin/env python3
"""Start the built mod on isolated Fabric dedicated servers and exercise its commands."""

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import dataclass
from functools import lru_cache
import hashlib
from http.client import HTTPConnection
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import tempfile
import time
from urllib.parse import quote
from urllib.request import urlopen
from uuid import uuid4
from zipfile import BadZipFile, ZipFile


ROOT = Path(__file__).resolve().parents[1]
MOJANG_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
FABRIC_META = "https://meta.fabricmc.net/v2/versions/loader"
FABRIC_MAVEN = "https://maven.fabricmc.net/"
DEFAULT_JAVA_ARGS = ("-Dsast_login.http.host=127.0.0.1", "-Dsast_login.http.port=0")
STARTED = re.compile(r'Done \([0-9.]+s\)!')
CALLBACK = re.compile(r"SAST login HTTP callback listening on 127\.0\.0\.1:(\d+)")
COMMAND_OUTPUT = ("Usage: /bind <token>", "Usage: /migrate <offline_username>")
MIXIN_ERRORS = re.compile(r"Mixin apply failed|MixinApplyError|InvalidInjectionException|"
                          r"InjectionError|InvalidMixinException|MixinTransformerError")


@dataclass(frozen=True)
class RuntimeFiles:
    vanilla: Path
    libraries: tuple
    main_class: str
    fabric_api: Path | None
    java_version: int


def properties(path):
    result = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        key, sep, value = line.partition("=")
        if sep and not key.lstrip().startswith("#"):
            result[key.strip()] = value.strip()
    return result


@lru_cache(maxsize=1)
def version_catalog():
    return read_json(ROOT / "gradle/minecraft-versions.json")


def version_settings(version):
    return {**properties(ROOT / "gradle.properties"), **version_catalog()[version]}


def download(url, target, algorithm=None, checksum=None):
    if target.is_file():
        if not checksum:
            return target
        with target.open("rb") as saved:
            actual = hashlib.file_digest(saved, algorithm).hexdigest()
        if actual == checksum:
            return target

    target.parent.mkdir(parents=True, exist_ok=True)
    temporary = target.with_name(f"{target.name}.{uuid4().hex}.part")
    for attempt in range(3):
        # A query string avoids reusing a partial CDN response on the last attempt.
        source = url if attempt < 2 else f"{url}?sast_smoke={uuid4().hex}"
        try:
            with urlopen(source, timeout=45) as response, temporary.open("wb") as output:
                if response.status != 200:
                    raise OSError(f"Unexpected HTTP status {response.status}")
                shutil.copyfileobj(response, output)
            if checksum:
                with temporary.open("rb") as saved:
                    actual = hashlib.file_digest(saved, algorithm).hexdigest()
                if actual != checksum:
                    raise OSError(f"Incorrect {algorithm} checksum")
            temporary.replace(target)
            return target
        except OSError as error:
            if attempt == 2:
                raise RuntimeError(f"Could not download {url}: {error}") from error
        finally:
            temporary.unlink(missing_ok=True)


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def maven_jar(name, base_url, cache, checksum=None):
    group, artifact, version = name.split(":")
    relative = f"{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.jar"
    return download(f"{base_url.rstrip('/')}/{quote(relative, safe='/')}",
                    cache / "maven" / relative, "sha256", checksum)


def prepare_runtime(version, settings, manifest, cache):
    vanilla_meta = next(entry for entry in manifest["versions"] if entry["id"] == version)
    vanilla_details = read_json(download(vanilla_meta["url"], cache / "mojang" / f"{version}.json",
                                         "sha1", vanilla_meta["sha1"]))
    server = vanilla_details["downloads"]["server"]
    vanilla = download(server["url"], cache / "mojang" / f"{version}-server.jar",
                       "sha1", server["sha1"])
    loader = settings["loader_version"]
    fabric = read_json(download(f"{FABRIC_META}/{version}/{loader}/server/json",
                                cache / "fabric" / f"{version}-{loader}.json"))
    libraries = tuple(maven_jar(lib["name"], lib["url"], cache, lib.get("sha256"))
                      for lib in fabric["libraries"])
    api_version = settings.get("fabric_version")
    api = maven_jar(f"net.fabricmc.fabric-api:fabric-api:{api_version}", FABRIC_MAVEN, cache) if api_version else None
    java_version = int(settings["java_version"])
    required_java = vanilla_details["javaVersion"]["majorVersion"]
    if java_version < required_java:
        raise RuntimeError(f"Configured Java {java_version}, Minecraft requires Java {required_java}")
    return RuntimeFiles(vanilla, libraries, fabric["mainClass"], api, java_version)


@lru_cache(maxsize=None)
def find_java(version):
    home = os.environ.get(f"JAVA_HOME_{version}")
    launcher = str(Path(home).resolve() / "bin" / ("java.exe" if os.name == "nt" else "java")) if home else shutil.which("java")
    if not launcher:
        raise RuntimeError(f"Set JAVA_HOME_{version} to a Java {version} installation")
    result = subprocess.run([launcher, "-version"], capture_output=True, text=True, check=True)
    match = re.search(r'version "(?:1\.)?(\d+)', result.stderr + result.stdout)
    if not match or int(match.group(1)) != version:
        raise RuntimeError(f"Set JAVA_HOME_{version} to a Java {version} installation, found {result.stderr.splitlines()[0]}")
    return launcher


def index_mod_jars(artifact_dir):
    artifacts = {}
    for path in sorted(artifact_dir.glob("sast_login-mc*.jar")):
        if path.name.endswith(("-sources.jar", "-dev.jar")):
            continue
        try:
            with ZipFile(path) as jar:
                metadata = json.loads(jar.read("fabric.mod.json"))
            if metadata["id"] != "sast_login":
                raise ValueError("expected Fabric mod ID sast_login")
            versions = metadata["depends"]["minecraft"]
            if isinstance(versions, str):
                versions = [versions]
            if not isinstance(versions, list) or not versions or not all(
                isinstance(version, str) and re.fullmatch(r"[0-9]+(?:\.[0-9]+)+", version)
                for version in versions
            ):
                raise ValueError("expected one or more exact Minecraft release versions")
        except (BadZipFile, KeyError, OSError, TypeError, ValueError) as error:
            raise RuntimeError(f"Could not read Fabric metadata in {path}: {error}") from error
        for version in set(versions):
            artifacts.setdefault(version, []).append(path)
    return artifacts


def find_mod(version, artifact_dir, artifacts=None):
    if artifacts is None:
        artifacts = index_mod_jars(artifact_dir)
    jars = artifacts.get(version, [])
    if len(jars) != 1:
        raise RuntimeError(f"Expected one plugin jar for Minecraft {version} in {artifact_dir}, found {len(jars)}")
    return jars[0]


def configure_server(run_dir, mod, fabric_api, port=0):
    mods = run_dir / "mods"
    mods.mkdir()
    shutil.copy2(mod, mods)
    if fabric_api:
        shutil.copy2(fabric_api, mods)
    config = run_dir / "config"
    config.mkdir()
    (config / "jwt-secret.txt").write_text("sast-login-smoke-test-secret\n", encoding="utf-8")
    (run_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (run_dir / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\n"
        "online-mode=false\nenforce-secure-profile=false\nwhite-list=false\n"
        "level-type=flat\nview-distance=3\nsimulation-distance=3\n"
        "spawn-protection=0\nenable-query=false\nenable-rcon=false\n",
        encoding="utf-8",
    )


def launch_command(runtime, java, java_args=(), memory=768):
    return [java, "-Xms128M", f"-Xmx{memory}M", "-XX:ActiveProcessorCount=2",
            *DEFAULT_JAVA_ARGS, *java_args, f"-Dfabric.gameJarPath={runtime.vanilla}",
            "-cp", os.pathsep.join(str(lib) for lib in runtime.libraries), runtime.main_class, "nogui"]


def wait_for_log(process, log_path, check, timeout, expected):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        log = log_path.read_text(encoding="utf-8", errors="replace")
        if process.poll() is not None:
            raise RuntimeError(f"Server exited with status {process.returncode} while waiting for {expected}")
        if MIXIN_ERRORS.search(log):
            raise RuntimeError("Mixin failure in server log")
        if check(log):
            return
        time.sleep(0.2)
    raise RuntimeError(f"Timed out waiting for {expected}")


def write_commands(process, commands):
    process.stdin.write("\n".join(commands) + "\n")
    process.stdin.flush()


def unused_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def verify_callback(port):
    connection = HTTPConnection("127.0.0.1", port, timeout=5)
    try:
        connection.request("GET", "/")
        response = connection.getresponse()
        if response.status != 405 or response.getheader("Allow") != "POST":
            raise RuntimeError(f"Unexpected callback response to GET: {response.status}")
    finally:
        connection.close()


def exercise_server(command, run_dir, log_path, timeout, client_command=()):
    environment = os.environ.copy()
    environment.pop("JWT_SECRET", None)
    with log_path.open("wb") as output:
        with subprocess.Popen(command, cwd=run_dir, stdin=subprocess.PIPE, stdout=output,
                              stderr=subprocess.STDOUT, text=True, encoding="utf-8",
                              env=environment) as process:
            try:
                wait_for_log(process, log_path, lambda log: STARTED.search(log) and CALLBACK.search(log),
                             timeout, "Minecraft and the SAST HTTP callback to start")
                log = log_path.read_text(encoding="utf-8", errors="replace")
                callback_port = CALLBACK.search(log).group(1)
                verify_callback(int(callback_port))
                write_commands(process, ("bind", "migrate"))
                wait_for_log(process, log_path, lambda log: all(text in log for text in COMMAND_OUTPUT),
                             15, "the bind and migrate commands to respond")
                if client_command:
                    auth_log = log_path.with_suffix(".auth.log")
                    with auth_log.open("wb") as client_output:
                        result = subprocess.run([*client_command, callback_port], timeout=120,
                                                stdout=client_output, stderr=subprocess.STDOUT)
                    if result.returncode:
                        raise RuntimeError(f"Player test exited with status {result.returncode}, see {auth_log}")
                write_commands(process, ("stop",))
                if process.wait(timeout=30) != 0:
                    raise RuntimeError(f"Server stopped with status {process.returncode}")
            finally:
                if process.poll() is None:
                    process.kill()
                    process.wait()

    log = log_path.read_text(encoding="utf-8", errors="replace")
    if "Stopping server" not in log or MIXIN_ERRORS.search(log):
        raise RuntimeError("Server log does not show a clean shutdown")


def test_version(version, args, manifest, logs, artifacts=None):
    settings = version_settings(version)
    runtime = prepare_runtime(version, settings, manifest, args.cache)
    if args.prepare_only:
        return f"Prepared Minecraft {version}"

    java = find_java(runtime.java_version)
    mod = find_mod(version, args.artifact_dir, artifacts)
    with tempfile.TemporaryDirectory(prefix=f"sast-login-{version}-") as directory:
        run_dir = Path(directory)
        port = unused_port() if args.auth_client else 0
        client = ("node", str(args.auth_client), version, str(port)) if args.auth_client else ()
        configure_server(run_dir, mod, runtime.fabric_api, port)
        command = launch_command(runtime, java, args.java_arg, args.memory)
        exercise_server(command, run_dir, logs / f"{version}.log", args.timeout, client)
    return f"PASS Minecraft {version} (Java {runtime.java_version})"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("versions", nargs="*", help="Minecraft releases (defaults to all configured releases)")
    parser.add_argument("--artifact-dir", type=Path, default=ROOT / "build" / "libs",
                        help="Directory of individual or shared Minecraft plugin jars")
    parser.add_argument("--cache", type=Path, default=Path(tempfile.gettempdir()) / "sast-login-smoke-cache")
    parser.add_argument("--logs", type=Path, default=ROOT / "build" / "smoke")
    parser.add_argument("--jobs", type=int, default=2, help="Maximum concurrent servers or downloads (default 2)")
    parser.add_argument("--timeout", type=int, default=180, help="Server startup timeout in seconds")
    parser.add_argument("--memory", type=int, default=768, help="Maximum heap for each server in MiB")
    parser.add_argument("--java-arg", action="append", default=[], help="Extra JVM argument (repeatable)")
    parser.add_argument("--auth-client", type=Path, help="Run a Node.js login test against each started server")
    parser.add_argument("--prepare-only", action="store_true", help="Download runtimes without starting servers")
    args = parser.parse_args()
    args.cache = args.cache.resolve()
    configured = version_catalog()
    versions = args.versions or sorted(configured, key=lambda version: tuple(map(int, version.split("."))))
    if missing := set(versions) - set(configured):
        parser.error(f"Unknown Minecraft releases: {', '.join(sorted(missing))}")
    if args.jobs < 1 or args.timeout < 1 or args.memory < 128:
        parser.error("Specify at least one job, a positive timeout, and at least 128 MiB per server")

    manifest = read_json(download(MOJANG_MANIFEST, args.cache / "mojang" / "manifest.json"))
    logs = None
    artifacts = None
    if not args.prepare_only:
        try:
            artifacts = index_mod_jars(args.artifact_dir)
        except RuntimeError as error:
            parser.error(str(error))
        args.logs.mkdir(parents=True, exist_ok=True)
        logs = Path(tempfile.mkdtemp(prefix="run-", dir=args.logs)).resolve()
        print(f"Server logs in {logs}", flush=True)

    failures = 0
    with ThreadPoolExecutor(max_workers=args.jobs) as executor:
        jobs = {executor.submit(test_version, version, args, manifest, logs, artifacts): version
                for version in dict.fromkeys(versions)}
        for job in as_completed(jobs):
            version = jobs[job]
            try:
                print(job.result(), flush=True)
            except (RuntimeError, OSError, ValueError, KeyError, StopIteration, subprocess.SubprocessError) as error:
                print(f"FAIL Minecraft {version}: {error}", flush=True)
                failures += 1
    print(f"{len(jobs) - failures}/{len(jobs)} Minecraft releases completed", flush=True)
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
