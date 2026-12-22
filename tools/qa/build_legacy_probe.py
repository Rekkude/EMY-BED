"""Build the QA-only legacy probe against the 1.8.8 API and plugin JAR.

Never package or deploy this probe. Output: build/legacy-probe.jar.
With --install copies it into the isolated build/legacy-188-lab/plugins.
"""
import argparse
import pathlib
import shutil
import subprocess
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
QA = ROOT / "tools" / "qa"
DEPS = ROOT / ".deps"
BUILD = ROOT / "build"
DIST = ROOT / "dist"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--install", action="store_true")
    args = parser.parse_args()
    api = DEPS / "1.8.8.jar"
    plugin = next(DIST.glob("EMY-BED-*-MC-1.8.8.jar"))
    ecj = DEPS / "ecj.jar"
    for path in (api, plugin, ecj):
        if not path.is_file():
            raise SystemExit("Missing " + str(path) + "; run tools/build.py --offline first")
    classes = BUILD / "legacy-probe-classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    proc = subprocess.run([
        "java", "-Xmx384m", "-jar", str(ecj), "-8", "-encoding", "UTF-8", "-proc:none",
        "-d", str(classes), "-cp", str(api) + ";" + str(plugin), str(QA / "LegacyProbe.java")
    ], capture_output=True, text=True, cwd=ROOT)
    if proc.returncode:
        raise SystemExit(proc.stdout + proc.stderr)
    output = BUILD / "legacy-probe.jar"
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        z.writestr("plugin.yml", (QA / "legacy-probe-plugin.yml").read_bytes())
        for path in sorted(classes.rglob("*.class")):
            z.writestr(path.relative_to(classes).as_posix(), path.read_bytes())
    with zipfile.ZipFile(output) as z:
        assert z.testzip() is None and "plugin.yml" in z.namelist()
        assert all(int.from_bytes(z.read(n)[6:8], "big") == 52
                   for n in z.namelist() if n.endswith(".class"))
    print(f"Legacy probe built: {output} ({output.stat().st_size} bytes)")
    if args.install:
        lab_plugins = BUILD / "legacy-188-lab" / "plugins"
        if not (lab_plugins.parent / "server.properties").is_file():
            raise SystemExit("Missing build/legacy-188-lab; run run_legacy_smoke.py first")
        target = lab_plugins / "legacy-probe.jar"
        shutil.copy2(output, target)
        print(f"Legacy probe installed: {target}")


if __name__ == "__main__":
    main()
