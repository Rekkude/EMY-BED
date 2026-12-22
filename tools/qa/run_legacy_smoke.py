"""Legacy smoke test: EMY-BED 1.8.8 JAR on Paper 1.8.8 with a portable Temurin JRE 8.

Downloads nothing unless --download is given. Cached binaries live in
build/legacy-188-cache and are verified against pinned SHA-256 values. The lab
(build/legacy-188-lab) is isolated: localhost only, no RCON/query, offline mode.
The server log is written to docs/evidence/legacy-1.8.8-smoke/server.log.

Usage:
    python tools/qa/run_legacy_smoke.py --download   # first run
    python tools/qa/run_legacy_smoke.py              # repeat
"""
import argparse
import hashlib
import pathlib
import shutil
import subprocess
import sys
import time
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
CACHE = ROOT / "build" / "legacy-188-cache"
LAB = ROOT / "build" / "legacy-188-lab"
JRE_DIR = ROOT / "build" / "legacy-188-jre8"
EVIDENCE = ROOT / "docs" / "evidence" / "legacy-1.8.8-smoke"
PORT = 25583

DOWNLOADS = {
    "OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip": (
        "https://github.com/adoptium/temurin8-binaries/releases/download/jdk8u514-b01/OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip",
        "24c1162da5716dc261a57544a9a97ab302f5b3bd425ebea68769a39a29af3efe"),
    "paper-1.8.8-445.jar": (
        "https://fill-data.papermc.io/v1/objects/7ff6d2cec671ef0d95b3723b5c92890118fb882d73b7f8fa0a2cd31d97c55f86/paper-1.8.8-445.jar",
        "7ff6d2cec671ef0d95b3723b5c92890118fb882d73b7f8fa0a2cd31d97c55f86"),
}


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def fetch(download):
    CACHE.mkdir(parents=True, exist_ok=True)
    for name, (url, expected) in DOWNLOADS.items():
        target = CACHE / name
        if not target.is_file():
            if not download:
                raise SystemExit(f"Falta {target}; ejecuta con --download")
            print(f"Descargando {url}", flush=True)
            urllib.request.urlretrieve(url, target)
        actual = sha256(target)
        if actual != expected:
            raise SystemExit(f"SHA-256 no coincide para {name}: {actual}")
        print(f"OK SHA-256 {name} {actual}", flush=True)


def jre_java():
    if not JRE_DIR.is_dir():
        with zipfile.ZipFile(CACHE / "OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip") as archive:
            archive.extractall(JRE_DIR)
    found = list(JRE_DIR.rglob("bin/java.exe"))
    if not found:
        raise SystemExit("java.exe no encontrado en el JRE 8 extraido")
    return found[0]


def prepare_lab():
    (LAB / "plugins").mkdir(parents=True, exist_ok=True)
    (LAB / "eula.txt").write_text("eula=true\n", encoding="ascii")
    (LAB / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=%d\nonline-mode=false\nenable-query=false\n"
        "enable-rcon=false\nlevel-name=world\nlevel-type=FLAT\ngenerate-structures=false\n"
        "spawn-protection=0\nmax-players=4\nview-distance=4\nmotd=EMY-BED legacy smoke\n"
        "difficulty=1\npvp=true\nallow-flight=true\n" % PORT, encoding="ascii")
    shutil.copy2(CACHE / "paper-1.8.8-445.jar", LAB / "paper-1.8.8.jar")
    jars = sorted((ROOT / "dist").glob("EMY-BED-*-MC-1.8.8.jar"))
    if not jars:
        raise SystemExit("No hay JAR 1.8.8 en dist/; ejecuta tools/build.py --version 1.8.8")
    plugin = jars[-1]
    shutil.copy2(plugin, LAB / "plugins" / plugin.name)
    print(f"Plugin: {plugin.name} SHA-256 {sha256(plugin)}", flush=True)


def run(java, timeout):
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    log_path = EVIDENCE / "server.log"
    started = time.time()
    proc = subprocess.Popen(
        [str(java), "-Xms256m", "-Xmx1024m", "-jar", "paper-1.8.8.jar", "nogui"],
        cwd=LAB, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", bufsize=1)
    checks = []
    with log_path.open("w", encoding="utf-8") as log:

        def pump(until, deadline):
            for line in proc.stdout:
                log.write(line)
                log.flush()
                if until and until in line:
                    return line
                if time.time() > deadline:
                    raise TimeoutError(f"Timeout esperando: {until}")
            raise RuntimeError("Servidor termino inesperadamente")

        def send(command, until, wait):
            print(f"> {command}", flush=True)
            log.write(f"> {command}\n")
            log.flush()
            proc.stdin.write(command + "\n")
            proc.stdin.flush()
            line = pump(until, time.time() + wait) if until else None
            if until:
                checks.append((command, until, line.strip()))
                print(f"  {line.strip()}", flush=True)
            else:
                time.sleep(wait)

        code = 1
        try:
            pump("Done (", time.time() + timeout)
            send("bed help", "/bed lista", 30)
            send("bed lista", None, 3)  # sin arenas publicadas no imprime nada
            send("bed help", "/bed lista", 30)  # confirma que la consola sigue procesando
            print("> stop", flush=True)
            log.write("> stop\n")
            log.flush()
            proc.stdin.write("stop\n")
            proc.stdin.flush()
            shutdown_seen = False
            for line in proc.stdout:
                log.write(line)
                log.flush()
                if "Stopping server" in line or "Closing Server" in line:
                    shutdown_seen = True
            code = proc.wait(timeout=120)
            checks.append(("stop", "Stopping server", shutdown_seen))
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
    result = "PASS" if code == 0 and all(marker for _, _, marker in checks) else f"FAIL exit={code}"
    print(f"LEGACY_SMOKE_{result} elapsed={time.time()-started:.1f}s log={log_path}", flush=True)
    return 0 if result == "PASS" else 1


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--download", action="store_true", help="descargar binarios si faltan")
    parser.add_argument("--timeout", type=int, default=240, help="segundos hasta 'Done ('")
    args = parser.parse_args()
    fetch(args.download)
    java = jre_java()
    version = subprocess.run([str(java), "-version"], capture_output=True, text=True).stderr.strip()
    print(version, flush=True)
    prepare_lab()
    sys.exit(run(java, args.timeout))


if __name__ == "__main__":
    main()
