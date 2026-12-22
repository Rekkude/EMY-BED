"""Reproducible end-to-end CLASSIC integration run on the disposable lab (25579).

Requires the current plugin JAR and classic-probe.jar already installed under
build/classic-recovery-lab/plugins (see tools/qa/build_probe.py --install).
Copies the client script into build/client-qa so the lab client stays in sync.
"""
import argparse
import pathlib
import shutil
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, ROOT, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server-jar", default="purpur.jar")
    parser.add_argument("--label", default="classic-integration")
    parser.add_argument("--evidence-dir", help="optional directory for server/client logs")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated localhost:25579 lab")
    for name in ("classic-probe.jar",):
        if not (LAB / "plugins" / name).is_file():
            raise RuntimeError("Missing " + name + " in lab plugins; run build_probe.py --install")
    arena = LAB / "plugins" / "RECODEX_BedWars" / "arenas" / "endgame2.yml"
    if not arena.is_file() or "mode: CLASSIC" not in arena.read_text():
        raise RuntimeError("Expected CLASSIC fixture endgame2.yml")
    shutil.copy2(ROOT / "tools" / "qa" / "classic_integration.cjs", CLIENT / "classic_integration.cjs")
    log_dir = pathlib.Path(args.evidence_dir) if args.evidence_dir else LAB
    if not log_dir.is_absolute():
        log_dir = ROOT / log_dir
    log_dir.mkdir(parents=True, exist_ok=True)
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", args.server_jar, "--nogui"],
                     LAB, args.label + "-server", log_dir=log_dir)
    try:
        print(server.until("Done (", 120), flush=True)
        client = Process(["node", "classic_integration.cjs"], CLIENT, args.label + "-client", log_dir=log_dir)
        try:
            print(client.until("QA_PASS_CLASSIC_INTEGRATION", 170, server), flush=True)
            if client.proc.wait(timeout=15):
                raise RuntimeError("Classic integration client failed")
        finally:
            client.close()
    finally:
        server.close(stop=True)
    print("QA_PASS_CLASSIC_INTEGRATION_RUN", flush=True)


if __name__ == "__main__":
    main()
