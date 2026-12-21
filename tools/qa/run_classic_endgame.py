"""Run classic_endgame.cjs against the existing isolated Purpur recovery fixture."""
import argparse
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

from run_classic_recovery import CLIENT, LAB, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--normal", action="store_true", help="two matches at normal speed")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated recovery fixture on localhost:25579")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, "endgame-server")
    try:
        print(server.until("Done (", 60), flush=True)
        if args.normal and not (LAB / "plugins/RECODEX_BedWars/arenas/endgame2.yml").is_file():
            server.send("bed studio classic endgame2 2")
            server.until("Arena lista: /rx join endgame2", 45)
        script = "classic_endgame_normal.cjs" if args.normal else "classic_endgame.cjs"
        client = Process(["node", script], CLIENT, "endgame-client")
        try:
            client.until("QA_PASS_ENDGAME_NORMAL" if args.normal else "QA_PASS_ENDGAME", 990 if args.normal else 65, server)
            for x, z, part in [(20, -42, "FOOT"), (20, -41, "HEAD"),
                               (-20, 42, "FOOT"), (-20, 41, "HEAD")]:
                server.send(f"rxqa recoverycheck {x} 121 {z} {part}")
                print(server.until("QA_CLASSIC_CLEAN", 8), flush=True)
        finally:
            client.close()
    finally:
        server.close(stop=True)


if __name__ == "__main__":
    main()
