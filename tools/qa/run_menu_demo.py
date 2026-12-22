"""Menu navigation + TEST mode E2E on the isolated 25579 lab (Purpur 1.21.4).

Requires the current plugin JAR installed in build/classic-recovery-lab.
Saves server/client logs into --evidence-dir and verifies the arena resets after
the TEST match is finalized.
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
    parser.add_argument("--label", default="menu-demo")
    parser.add_argument("--evidence-dir", default="docs/evidence/overhaul-2026-12-22")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated localhost:25579 lab")
    evidence = pathlib.Path(args.evidence_dir)
    if not evidence.is_absolute():
        evidence = ROOT / evidence
    evidence.mkdir(parents=True, exist_ok=True)
    shutil.copy2(ROOT / "tools" / "qa" / "menu_demo.cjs", CLIENT / "menu_demo.cjs")
    results = LAB / "plugins" / "RECODEX_BedWars" / "results.tsv"
    stats_before = results.read_bytes() if results.is_file() else b""
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, args.label + "-server", log_dir=evidence)
    try:
        server.until("Done (", 120)
        client = Process(["node", "menu_demo.cjs"], CLIENT, args.label + "-client", log_dir=evidence)
        try:
            client.until("QA_PASS_MENU_DEMO", 260, server)
            if client.proc.wait(timeout=20) != 0:
                raise RuntimeError("Menu demo client failed")
        finally:
            client.close()
        stats_after = results.read_bytes() if results.is_file() else b""
        if stats_after != stats_before:
            raise RuntimeError("results.tsv changed during TEST matches")
        print("Stats untouched during TEST: OK", flush=True)
        # The TEST arena must reset to WAITING after finishing.
        deadline = time.time() + 30
        while time.time() < deadline:
            server.send("bed list")
            try:
                line = server.until("endgame2", 5)
            except RuntimeError:
                continue
            if "WAITING" in line:
                print("Arena reset OK:", line.strip(), flush=True)
                break
            time.sleep(1)
        else:
            raise RuntimeError("Arena did not return to WAITING after TEST")
    finally:
        server.close(stop=True)
    print("QA_PASS_MENU_DEMO_RUN", flush=True)


if __name__ == "__main__":
    main()

