"""Real legacy functional QA: CLASSIC on Paper 1.8.8 + Temurin JRE 8 + Mineflayer 1.8.8.

Reuses the isolated build/legacy-188-lab and portable JRE from run_legacy_smoke.py.
Creates the disposable legacyqa arena (quick + options CLASSIC: BEACON nexus,
virtual credits; real beds/Smart Defense/physical economy are unavailable on 1.8.8),
runs tools/qa/legacy_classic.cjs with the QA-only legacy probe, verifies reset/journal/
session cleanup and writes server/client logs plus summary.json under
docs/evidence/legacy-1.8.8-classic (or --evidence-dir).
"""
import argparse
import hashlib
import json
import os
import pathlib
import shutil
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "qa"))
from run_classic_recovery import Process

LAB = ROOT / "build" / "legacy-188-lab"
CLIENT = ROOT / "build" / "client-qa"
JRE = ROOT / "build" / "legacy-188-jre8"
PLUGIN_DIR = LAB / "plugins" / "RECODEX_BedWars"
ARENA_ID = "legacyqa"


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def cleanup():
    for path in [PLUGIN_DIR / "arenas" / (ARENA_ID + ".yml"),
                 PLUGIN_DIR / "arenas" / (ARENA_ID + ".journal")]:
        if path.exists():
            path.unlink()
    for d in [PLUGIN_DIR / "sessions", PLUGIN_DIR / "shop-profiles"]:
        if d.is_dir():
            for p in d.glob("*.yml"):
                p.unlink()
    world = LAB / ("rx_" + ARENA_ID)
    if world.exists():
        shutil.rmtree(world)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--evidence-dir", default=str(ROOT / "docs" / "evidence" / "legacy-1.8.8-classic"))
    parser.add_argument("--label", default="legacy-classic")
    args = parser.parse_args()
    evidence = pathlib.Path(args.evidence_dir)
    if not evidence.is_absolute():
        evidence = ROOT / evidence
    evidence.mkdir(parents=True, exist_ok=True)
    for required in [LAB / "paper-1.8.8.jar", LAB / "plugins" / "legacy-probe.jar",
                     JRE]:
        if not required.exists():
            raise SystemExit(f"Missing {required}; run run_legacy_smoke.py and build_legacy_probe.py --install first")
    java = next(JRE.rglob("bin/java.exe"))
    plugin_jar = next((LAB / "plugins").glob("EMY-BED-*-MC-1.8.8.jar"))
    properties = (LAB / "server.properties").read_text()
    if "server-ip=127.0.0.1" not in properties or "server-port=25583" not in properties:
        raise RuntimeError("Expected isolated localhost:25583 legacy lab")
    shutil.copy2(ROOT / "tools" / "qa" / "legacy_classic.cjs", CLIENT / "legacy_classic.cjs")
    cleanup()
    started = time.time()
    markers = []
    server = Process([str(java), "-Xms256m", "-Xmx1024m", "-jar", "paper-1.8.8.jar", "nogui"],
                     LAB, args.label + "-server", log_dir=evidence)
    client = None
    try:
        server.until("Done (", 180)
        markers.append("STARTUP")
        def run(cmd, until, timeout=30):
            server.send(cmd)
            line = server.until(until, timeout)
            markers.append(cmd)
            return line
        run("rx studio quick legacyqa 2", "Arena lista: /rx join legacyqa")
        run("rx studio unpublish legacyqa", "Borrador editable")
        opts = run("rx studio options legacyqa CLASSIC 2 64 98", "Aviso: arena CLASSIC con nexo BEACON heredado")
        run("rx studio validate legacyqa", "Validacion correcta")
        run("rx studio publish legacyqa", "Publicada: /rx join legacyqa")
        run("rx studio classic tryclassic 2", "Camas reales requieren Bukkit con BlockData")
        if (PLUGIN_DIR / "arenas" / "tryclassic.yml").exists() or (LAB / "rx_tryclassic").exists():
            raise RuntimeError("Blocked classic arena left artifacts")
        env = dict(os.environ, EMY_LAB_PORT="25583", EMY_ARENA=ARENA_ID)
        client = Process(["node", "legacy_classic.cjs"], CLIENT, args.label + "-client",
                         log_dir=evidence, env=env)
        client.until("QA_PASS_LEGACY_CLASSIC", 190, server)
        if client.proc.wait(timeout=20) != 0:
            raise RuntimeError("Legacy classic client failed")
        client.close()
        client = None
        markers.append("QA_PASS_LEGACY_CLASSIC")
        time.sleep(2)
        # Reset/journal/session cleanup and arena state after the match.
        deadline = time.time() + 20
        cleaned = False
        while time.time() < deadline:
            server.send("rxqal checkblock rx_legacyqa -40 121 3 AIR")
            try:
                line = server.until("QA_BLOCK_", 3)
            except RuntimeError:
                continue
            if "QA_BLOCK_OK AIR" in line:
                cleaned = True
                break
            time.sleep(0.5)
        if not cleaned:
            raise RuntimeError("Placed block was not reset to AIR")
        markers.append("RESET_BLOCK_AIR")
        if (PLUGIN_DIR / "arenas" / (ARENA_ID + ".journal")).exists():
            raise RuntimeError("Journal left behind after reset")
        sessions = list((PLUGIN_DIR / "sessions").glob("*.yml")) if (PLUGIN_DIR / "sessions").is_dir() else []
        if sessions:
            raise RuntimeError("Sessions left behind: " + ", ".join(p.name for p in sessions))
        markers.append("NO_JOURNAL_NO_SESSIONS")
        server.send("rxqal checkblock rx_legacyqa 46 121 -3 BEACON")
        markers.append(server.until("QA_BLOCK_OK BEACON", 5))
        server.send("rxqal checkblock rx_legacyqa -46 121 3 BEACON")
        markers.append(server.until("QA_BLOCK_OK BEACON", 5))
        server.send("bed list")
        markers.append(server.until("WAITING", 8))
        server.close(stop=True)
        exit_code = server.proc.returncode
        if exit_code != 0:
            raise RuntimeError(f"Server stop exit={exit_code}")
        markers.append("CLEAN_STOP")
    finally:
        if client is not None:
            client.close()
        server.close(stop=True)
    log_text = (evidence / (args.label + "-server.log")).read_text(encoding="utf-8", errors="replace")
    errors = [line.strip() for line in log_text.splitlines()
              if any(w in line for w in ("ERROR", "Exception", "SEVERE", "Bloqueo por restauracion"))]
    summary = {
        "result": "PASS" if not errors else "PASS_WITH_ERROR_LINES",
        "markers": markers,
        "error_lines": errors,
        "elapsed_seconds": round(time.time() - started, 1),
        "java": "Temurin JRE 8u514-b01 (jdk8u514-b01)",
        "paper_jar": "paper-1.8.8-445.jar",
        "paper_sha256": sha256(LAB / "paper-1.8.8.jar"),
        "plugin_jar": plugin_jar.name,
        "plugin_sha256": sha256(plugin_jar),
        "probe_sha256": sha256(LAB / "plugins" / "legacy-probe.jar"),
        "arena": ARENA_ID + ".yml",
        "note": "CLASSIC legacy: BEACON nexus + virtual credits; no BlockData beds, Smart Defense or physical economy on 1.8.8.",
    }
    (evidence / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    print("LEGACY_CLASSIC_RESULT", json.dumps({"result": summary["result"], "elapsed": summary["elapsed_seconds"],
                                                "errors": len(errors)}, ensure_ascii=False), flush=True)
    print("Logs:", evidence, flush=True)
    if errors:
        print("\n".join(errors[:20]), flush=True)
        sys.exit(2)


if __name__ == "__main__":
    main()
