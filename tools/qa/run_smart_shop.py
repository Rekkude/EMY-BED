"""Exercise both SmartShop economies and preferences across a server restart."""
import argparse
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, Process


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode", choices=("classic", "blitz"), help="run a single prepared fixture")
    args = parser.parse_args()
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated lab on localhost:25579")
    for mode in (args.mode,) if args.mode else ("classic", "blitz"):
        label = "shop-" + mode
        server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                         LAB, label + "-server")
        try:
            print(server.until("Done (", 90), flush=True)
            client = Process(["node", "smart_shop.cjs", mode], CLIENT, label + "-client")
            try:
                client.until("QA_PASS_SMART_SHOP_" + mode.upper(), 90, server)
                if client.proc.wait(timeout=10):
                    raise RuntimeError("SmartShop client failed")
            finally:
                client.close()
        finally:
            server.close(stop=True)


if __name__ == "__main__":
    main()
