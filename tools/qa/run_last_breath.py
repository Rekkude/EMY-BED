"""Exercise experimental Last Breath in the isolated Purpur recovery lab."""
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, Process


def main():
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated recovery fixture on localhost:25579")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, "breath-server")
    try:
        print(server.until("Done (", 90), flush=True)
        client = Process(["node", "last_breath.cjs"], CLIENT, "breath-client")
        try:
            client.until("QA_PASS_LAST_BREATH", 65, server)
            if client.proc.wait(timeout=10) != 0:
                raise RuntimeError("Last Breath client failed")
        finally:
            client.close()
    finally:
        server.close(stop=True)


if __name__ == "__main__":
    main()
