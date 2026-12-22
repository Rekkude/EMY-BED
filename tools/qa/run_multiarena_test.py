"""Two simultaneous TEST arenas E2E on the isolated 25579 lab (Purpur 1.21.4).

Requires the current plugin JAR and classic-probe.jar in build/classic-recovery-lab.
Verifies isolation, independent timers and finishing, reconnect, restore and that
results.tsv is not written for TEST matches.
"""
import argparse
import pathlib
import shutil
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, ROOT, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--label", default="multiarena-test")
    parser.add_argument("--evidence-dir", default="docs/evidence/overhaul-2026-12-22")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated localhost:25579 lab")
    if not (LAB / "plugins" / "classic-probe.jar").is_file():
        raise RuntimeError("Missing classic-probe.jar; run build_probe.py --install")
    evidence = pathlib.Path(args.evidence_dir)
    if not evidence.is_absolute():
        evidence = ROOT / evidence
    evidence.mkdir(parents=True, exist_ok=True)
    shutil.copy2(ROOT / "tools" / "qa" / "multiarena_test.cjs", CLIENT / "multiarena_test.cjs")
    results = LAB / "plugins" / "RECODEX_BedWars" / "results.tsv"
    stats_before = results.read_bytes() if results.is_file() else b""
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, args.label + "-server", log_dir=evidence)
    try:
        server.until("Done (", 120)
        client = Process(["node", "multiarena_test.cjs"], CLIENT, args.label + "-client", log_dir=evidence)
        try:
            client.until("QA_PASS_MULTIARENA_TEST", 260, server)
            if client.proc.wait(timeout=20) != 0:
                raise RuntimeError("Multiarena client failed")
        finally:
            client.close()
        stats_after = results.read_bytes() if results.is_file() else b""
        if stats_after != stats_before:
            raise RuntimeError("results.tsv changed during TEST matches")
        print("Stats untouched during TEST: OK", flush=True)
        deadline = time.time() + 40
        waiting = set()
        while time.time() < deadline and len(waiting) < 2:
            server.send("bed list")
            for arena in ("endgame2", "recovery"):
                try:
                    line = server.until(arena, 8)
                except RuntimeError:
                    continue
                if "WAITING" in line:
                    waiting.add(arena)
            time.sleep(1)
        if len(waiting) < 2:
            raise RuntimeError("Arenas did not return to WAITING: " + ", ".join(sorted(waiting)))
        print("Arena reset OK:", ", ".join(sorted(waiting)), flush=True)
    finally:
        server.close(stop=True)
    print("QA_PASS_MULTIARENA_TEST_RUN", flush=True)


if __name__ == "__main__":
    main()
