"""Build the isolated QA probe plugin used only by disposable lab servers.

Uses the locally locked ECJ and API jars under .deps and the compiled plugin jar
from dist/. Never package or deploy this probe in production.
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
    parser.add_argument("--api", default="1.21.4")
    parser.add_argument("--output", default=str(BUILD / "classic-probe.jar"))
    parser.add_argument("--install", action="store_true",
                        help="copy the built probe into build/classic-recovery-lab/plugins")
    args = parser.parse_args()
    api = DEPS / (args.api + ".jar")
    plugin = next(DIST.glob("EMY-BED-*-MC-" + args.api + ".jar"))
    ecj = DEPS / "ecj.jar"
    for path in (api, plugin, ecj):
        if not path.is_file():
            raise SystemExit("Missing " + str(path) + "; run tools/build.py --offline first")
    classes = BUILD / "classic-probe-classes"
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    sources = [str(QA / "Probe.java"), str(QA / "PreviewChecks.java")]
    proc = subprocess.run([
        "java", "-Xmx384m", "-jar", str(ecj), "-8", "-encoding", "UTF-8", "-proc:none",
        "-d", str(classes), "-cp", str(api) + ";" + str(plugin), *sources
    ], capture_output=True, text=True, cwd=ROOT)
    if proc.returncode:
        raise SystemExit(proc.stdout + proc.stderr)
    resources = {"plugin.yml": (QA / "probe-plugin.yml").read_bytes()}
    output = pathlib.Path(args.output)
    if not output.is_absolute():
        output = ROOT / output
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for name, data in resources.items():
            z.writestr(name, data)
        for path in sorted(classes.rglob("*.class")):
            z.writestr(path.relative_to(classes).as_posix(), path.read_bytes())
    with zipfile.ZipFile(output) as z:
        assert z.testzip() is None and "plugin.yml" in z.namelist()
        assert all(int.from_bytes(z.read(n)[6:8], "big") == 52
                   for n in z.namelist() if n.endswith(".class"))
    print(f"Probe built: {output} ({output.stat().st_size} bytes)")
    if args.install:
        lab_plugins = BUILD / "classic-recovery-lab" / "plugins"
        if not (lab_plugins.parent / "server.properties").is_file():
            raise SystemExit("Missing classic-recovery-lab; refusing to install probe")
        target = lab_plugins / "classic-probe.jar"
        shutil.copy2(output, target)
        print(f"Probe installed: {target}")


if __name__ == "__main__":
    main()
