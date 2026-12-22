"""Short preview catalog/defense/native bow integration in the existing disposable lab."""
import argparse
import pathlib
import sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import CLIENT, LAB, Process

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server-jar",default="purpur.jar")
    parser.add_argument("--label",default="purpur")
    args=parser.parse_args()
    props = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in props or "server-port=25579" not in props:
        raise RuntimeError("Expected localhost:25579 lab")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", args.server_jar, "--nogui"], LAB, "preview-"+args.label+"-server")
    try:
        print(server.until("Done (", 100), flush=True)
        client = Process(["node", "preview.cjs"], CLIENT, "preview-"+args.label+"-client")
        try:
            client.until("QA_PREVIEW_COMPLETE", 150, server)
            if client.proc.wait(timeout=10) != 0: raise RuntimeError("Preview client failed")
        finally:
            client.close()
    finally:
        server.close(stop=True)

if __name__ == "__main__": main()
