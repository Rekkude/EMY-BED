"""Exercise experimental Last Breath in the isolated Purpur recovery lab."""
import argparse
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    feature = parser.add_mutually_exclusive_group()
    feature.add_argument("--restart", action="store_true", help="stop while downed and verify restoration")
    feature.add_argument("--regen", action="store_true", help="exercise Inner Regen instead")
    args = parser.parse_args()
    label = "regen" if args.regen else "breath-restart" if args.restart else "breath"
    script = "inner_regen.cjs" if args.regen else "last_breath.cjs"
    marker = "QA_PASS_INNER_REGEN" if args.regen else "QA_PASS_LAST_BREATH"
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated recovery fixture on localhost:25579")
    java = ["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"]
    server = Process(java, LAB, label + "-server")
    try:
        print(server.until("Done (", 90), flush=True)
        client_args = ["node", script]
        if args.restart:
            client_args.append("--prepare-restart")
            marker = "QA_BREATH_RESTART_READY"
        client = Process(client_args, CLIENT, label + "-client")
        try:
            client.until(marker, 95, server)
            if args.restart:
                server.close(stop=True)
            elif client.proc.wait(timeout=10) != 0:
                raise RuntimeError(label + " client failed")
        finally:
            client.close()
    finally:
        server.close(stop=True)

    if args.restart:
        server = Process(java, LAB, "breath-restarted-server")
        try:
            print(server.until("Done (", 90), flush=True)
            client = Process(["node", script, "--verify-restart"], CLIENT, "breath-restarted-client")
            try:
                client.until("QA_PASS_BREATH_RESTART", 30, server)
                if client.proc.wait(timeout=10) != 0:
                    raise RuntimeError("Restart verification failed")
            finally:
                client.close()
        finally:
            server.close(stop=True)


if __name__ == "__main__":
    main()
