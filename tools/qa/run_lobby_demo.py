"""Lobby/prelobby HUD E2E on the isolated 25579 lab (Purpur 1.21.4).

Requires the current plugin JAR in build/classic-recovery-lab. Verifies the lobby
sidebar/BossBar on login, the arena switch on join and the lobby restore on leave.
"""
import argparse
import pathlib
import shutil
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, ROOT, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--label", default="lobby-demo")
    parser.add_argument("--evidence-dir", default="docs/evidence/overhaul-2026-12-22")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated localhost:25579 lab")
    evidence = pathlib.Path(args.evidence_dir)
    if not evidence.is_absolute():
        evidence = ROOT / evidence
    evidence.mkdir(parents=True, exist_ok=True)
    shutil.copy2(ROOT / "tools" / "qa" / "lobby_demo.cjs", CLIENT / "lobby_demo.cjs")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, args.label + "-server", log_dir=evidence)
    try:
        server.until("Done (", 120)
        client = Process(["node", "lobby_demo.cjs"], CLIENT, args.label + "-client", log_dir=evidence)
        try:
            client.until("QA_PASS_LOBBY_DEMO", 150, server)
            if client.proc.wait(timeout=20) != 0:
                raise RuntimeError("Lobby demo client failed")
        finally:
            client.close()
    finally:
        server.close(stop=True)
    print("QA_PASS_LOBBY_DEMO_RUN", flush=True)


if __name__ == "__main__":
    main()
