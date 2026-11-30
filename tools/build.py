#!/usr/bin/env python3
"""Build a CLDC-preverified MIDlet with the pinned LLM-J2ME-SUITE toolchain."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SUITE_REV = "f56429fa2df6e84b364317e124b27bba02461f44"
JDK_REV = "7be76e541810614e3627d42c68759fab16055b7b"
NAME = "OpenSM3D-symbian-perf"


def run(*args, **kwargs):
    subprocess.run([str(arg) for arg in args], cwd=ROOT, check=True, **kwargs)


def checkout(path, url, revision):
    if not (path / ".git").exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        run("git", "clone", "--depth", "1", url, path)
    head = subprocess.check_output(["git", "-C", str(path), "rev-parse", "HEAD"], text=True).strip()
    if head != revision:
        run("git", "-C", path, "fetch", "--depth", "1", "origin", revision)
        run("git", "-C", path, "checkout", "--detach", revision)


def write_zip(path, files):
    with zipfile.ZipFile(path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        # Fixed metadata makes identical inputs reproducible.
        for name, data in sorted(files.items()):
            info = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            archive.writestr(info, data, compresslevel=9)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-dir", type=Path, default=ROOT / "artifacts")
    args = parser.parse_args()
    cache = ROOT / ".cache"
    suite = cache / "j2me-suite"
    jdk = cache / "jdk8"
    checkout(suite, "https://github.com/klaxons1/LLM-J2ME-SUITE.git", SUITE_REV)
    checkout(jdk, "https://github.com/klaxons1/tools_linux_jdk8.git", JDK_REV)
    for directory in (jdk / "bin", jdk / "jre/bin"):
        for executable in directory.iterdir():
            if executable.is_file():
                executable.chmod(executable.stat().st_mode | 0o111)
    java = jdk / "bin/java"
    javac = jdk / "bin/javac"
    run(java, "-version")
    libraries = [suite / "uei" / name for name in ("cldc11.jar", "midp21.jar", "jsr184.jar", "jsr135.jar")]
    classpath = os.pathsep.join(map(str, libraries))
    work = cache / "midlet-build"
    if work.exists():
        shutil.rmtree(work)
    classes = work / "classes"
    tests = work / "tests"
    classes.mkdir(parents=True)
    tests.mkdir()
    sources = sorted((ROOT / "SM3D/src").rglob("*.java"))
    run("python3", ROOT / "tools/check_m3g_alpha.py")
    run(javac, "-encoding", "UTF-8", "-g:none", "-source", "1.3", "-target", "1.3",
        "-bootclasspath", classpath, "-d", classes, *sources)
    run(javac, "-encoding", "UTF-8", "-cp", str(classes) + os.pathsep + classpath,
        "-d", tests, ROOT / "tests/code/PerformanceRegression.java")
    run(java, "-Djava.awt.headless=true", "-cp", os.pathsep.join((str(tests), str(classes), classpath)),
        "code.PerformanceRegression", ROOT)
    manifest = {
        "Manifest-Version": "1.0",
        "MIDlet-1": "Stalker Mobile 3D,/icon.png,code.Main",
        "MIDlet-Name": "Stalker Mobile 3D",
        "MIDlet-Vendor": "Freeware",
        "MIDlet-Version": "1.2.5",
        "MIDlet-Icon": "/icon.png",
        "MicroEdition-Configuration": "CLDC-1.1",
        "MicroEdition-Profile": "MIDP-2.0",
        "ShowFPS": "0",
    }
    manifest_bytes = ("\r\n".join(key + ": " + value for key, value in manifest.items()) + "\r\n\r\n").encode("utf-8")
    resources = {path.relative_to(ROOT / "SM3D/res").as_posix(): path.read_bytes()
                 for path in sorted((ROOT / "SM3D/res").rglob("*")) if path.is_file()}
    entries = {path.relative_to(classes).as_posix(): path.read_bytes()
               for path in sorted(classes.rglob("*.class"))}
    entries.update(resources)
    entries["META-INF/MANIFEST.MF"] = manifest_bytes
    raw = work / "unverified.jar"
    verified = work / "preverified.jar"
    write_zip(raw, entries)
    configuration = work / "preverify.pro"
    configuration.write_text("\n".join([
        "-injars '" + str(raw) + "'",
        "-outjars '" + str(verified) + "'",
        "-libraryjars '" + str(libraries[0]) + "'",
        "-libraryjars '" + str(libraries[1]) + "'(!java/**,!javax/microedition/io/**)",
        "-libraryjars '" + str(libraries[2]) + "'",
        "-libraryjars '" + str(libraries[3]) + "'(!javax/microedition/media/**)",
        "-dontshrink", "-dontoptimize", "-dontobfuscate", "-microedition", "-target 1.3",
        "-keep class code.** { *; }", "",
    ]))
    run(java, "-jar", suite / "libs/proguard.jar", "@" + str(configuration))
    output = args.output_dir.resolve()
    output.mkdir(parents=True, exist_ok=True)
    jar = output / (NAME + ".jar")
    # Repack only; do not alter ProGuard's preverified class bytes.
    with zipfile.ZipFile(verified) as archive:
        entries = {name: archive.read(name) for name in archive.namelist() if not name.endswith("/")}
    entries["META-INF/MANIFEST.MF"] = manifest_bytes
    write_zip(jar, entries)
    jad = dict(manifest)
    jad["MIDlet-Jar-URL"] = jar.name
    jad["MIDlet-Jar-Size"] = str(jar.stat().st_size)
    (output / (NAME + ".jad")).write_bytes(
        ("\r\n".join(key + ": " + value for key, value in jad.items()) + "\r\n").encode("utf-8"))
    source_hash = hashlib.sha256()
    for path in sorted(sources + [path for path in (ROOT / "SM3D/res").rglob("*") if path.is_file()]):
        source_hash.update(path.relative_to(ROOT).as_posix().encode("utf-8") + b"\0" + path.read_bytes() + b"\0")
    (output / "build-info.json").write_text(json.dumps({
        "suite_revision": SUITE_REV,
        "jdk_revision": JDK_REV,
        "source_and_resources_sha256": source_hash.hexdigest(),
        "java_target": "1.3 (class version 47.0)",
        "preverification": "ProGuard 6.2.2 -microedition; shrinking/optimization/obfuscation disabled",
        "device_tested": False,
    }, indent=2) + "\n")
    run(java, "-Djava.awt.headless=true", "-Xverify:all", "-cp",
        os.pathsep.join((str(tests), str(jar), classpath)), "code.PerformanceRegression", ROOT)
    run("python3", ROOT / "tools/verify_midlet.py", jar)
    checksum_files = [jar, output / (NAME + ".jad"), output / "build-info.json"]
    (output / "SHA256SUMS").write_text("".join(
        hashlib.sha256(path.read_bytes()).hexdigest() + "  " + path.name + "\n" for path in checksum_files))
    print("Built:", jar)
    print("SHA-256:", hashlib.sha256(jar.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
