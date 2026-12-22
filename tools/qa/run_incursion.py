"""Incursion runtime and short matched Purpur samples in the isolated localhost lab."""
import argparse
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", choices=["control", "active", "restart", "restarted"])
    args = parser.parse_args()
    stages = [args.stage] if args.stage else ["control", "active", "restart", "restarted"]
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated lab on localhost:25579")
    markers = {"control": "QA_PASS_INC_CONTROL", "active": "QA_PASS_INC_ACTIVE",
               "restart": "QA_INC_RESTART_READY", "restarted": "QA_PASS_INC_RESTART"}
    for stage in stages:
        server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                         LAB, "incursion-" + stage + "-server")
        try:
            print(server.until("Done (", 90), flush=True)
            if stage == "control":
                server.send("rxqa inccontrol")
                server.until("QA_INC_CONTROL", 10)
            client = Process(["node", "incursion.cjs", stage], CLIENT, "incursion-" + stage + "-client")
            try:
                client.until(markers[stage], 105, server)
                if stage == "restart":
                    server.close(stop=True)
                elif client.proc.wait(timeout=10):
                    raise RuntimeError("Incursion client failed")
            finally:
                client.close()
        finally:
            server.close(stop=True)


if __name__ == "__main__":
    main()
