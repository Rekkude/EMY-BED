"""FRACTURE end-to-end run in the disposable 25579 lab with the current probe.

Creates the 'fracture' arena when absent (rx studio fracture fracture), runs the
protocol client (draft, journaled placement, phase bridge, carry/anchor/fallback,
collapse and inventory restore), verifies reset geometry/journal/snapshots, then
removes the temporary arena by default so the lab returns to its base fixtures.
"""
import argparse
import os
import pathlib
import shutil
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, ROOT, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--keep", action="store_true", help="leave fracture arena/world in the lab")
    parser.add_argument("--label", default="fracture")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated localhost:25579 lab")
    if not (LAB / "plugins" / "classic-probe.jar").is_file():
        raise RuntimeError("Missing classic-probe.jar in lab plugins; run build_probe.py --install")
    shutil.copy2(ROOT / "tools" / "qa" / "fracture.cjs", CLIENT / "fracture.cjs")
    arena = LAB / "plugins" / "RECODEX_BedWars" / "arenas" / "fracture.yml"
    world = LAB / "rx_fracture"
    if world.exists() and not arena.exists():
        raise RuntimeError("Orphan rx_fracture world without arena config; clean it first")
    sessions = LAB / "plugins" / "RECODEX_BedWars" / "sessions"
    old_sessions = {p.name: p.stat().st_mtime for p in sessions.glob("*.yml")} if sessions.is_dir() else {}
    started = time.time()
    env = dict(os.environ, EMY_LAB_PORT="25579")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, args.label + "-server")
    client = None
    try:
        print(server.until("Done (", 120), flush=True)
        if not arena.is_file():
            server.send("rx studio fracture fracture")
            print(server.until("Arena lista: /rx join fracture", 60), flush=True)
        server.send("rx studio validate fracture")
        print(server.until("Validacion correcta", 20), flush=True)
        client = Process(["node", "fracture.cjs"], CLIENT, args.label + "-client", env=env)
        print(client.until("CLIENTS_CONNECTED", 45, server), flush=True)
        server.send("clear FQA_A")
        server.send("clear FQA_B")
        server.send("give FQA_A minecraft:diamond 3")
        server.send("give FQA_B minecraft:diamond 5")
        print(client.until("FRACTURE PASS", 260, server), flush=True)
        if client.proc.wait(timeout=15):
            raise RuntimeError("FRACTURE client failed")
        client.close()
        client = None
        server.send("rx list")
        time.sleep(1)
        server.send("rxqa resetcheck")
        print(server.until("QA_PASS_RESET GEOMETRY", 30), flush=True)
        time.sleep(2)
        if (arena.parent / "fracture.journal").exists():
            raise RuntimeError("fracture journal left behind")
        leftovers = [p.name for p in sessions.glob("*.yml")
                     if p.name not in old_sessions or p.stat().st_mtime > started]
        if leftovers:
            raise RuntimeError("Sessions left behind: " + ", ".join(leftovers))
        print("QA_PASS_FRACTURE_LAB", flush=True)
    finally:
        if client is not None:
            client.close()
        server.close(stop=True)
        if not args.keep:
            if arena.exists():
                arena.unlink()
            if world.exists():
                shutil.rmtree(world)


if __name__ == "__main__":
    main()
