"""Measure progressive active CLASSIC arenas, two protocol clients per arena."""
import pathlib
import re
import subprocess
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import Process, ROOT, CLIENT

LAB = ROOT / "build" / "classic-load-lab"


def main():
    properties = (LAB / "server.properties").read_text()
    if not re.search(r"^server-ip=127\.0\.0\.1$", properties, re.M) or not re.search(r"^server-port=25580$", properties, re.M):
        raise RuntimeError("Expected isolated lab on localhost:25580")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"], LAB, "load-server", LAB)
    client = None
    try:
        server.until("Done (", timeout=120)
        root = LAB / "plugins" / "RECODEX_BedWars"
        arenas = root / "arenas"
        for n in range(1, 9):
            if not (arenas / f"load{n}.yml").exists():
                server.send(f"bed studio classic load{n} 2")
                server.until(f"Arena lista: /rx join load{n}")
        for n in [1, 2, 4, 8]:
            client = Process(["node", str(CLIENT / "classic_load.cjs"), str(n)], CLIENT, f"clients-{n}", LAB)
            client.until("STAGE_READY", timeout=60, server=server)
            server.send("rxqa loadsample")
            first = server.until("QA_LOAD")
            t1 = time.monotonic()
            time.sleep(12)
            server.send("rxqa loadsample")
            last = server.until("QA_LOAD")
            t2 = time.monotonic()
            pid = server.proc.pid
            memory = subprocess.check_output(["powershell.exe", "-NoProfile", "-Command",
                                              f"[math]::Round((Get-Process -Id {pid}).WorkingSet64/1MB,1)"],
                                             text=True).strip()
            if f"players={n*2} " not in first or f"players={n*2} " not in last:
                raise RuntimeError("Population mismatch: " + first + " / " + last)
            cpu1 = int(re.search(r"cpuNs=(\d+)", first)[1])
            cpu2 = int(re.search(r"cpuNs=(\d+)", last)[1])
            client.until("STAGE_END")
            start = time.monotonic()
            client.until("STAGE_RESTORED", timeout=25)
            assert client.proc.wait(timeout=10) == 0
            while list((root / "sessions").glob("*.yml")) or list(arenas.glob("load*.journal")):
                if time.monotonic()-start > 25:
                    raise RuntimeError("Arena recovery timeout")
                time.sleep(.1)
            print(f"STAGE {n} cpuCores={(cpu2-cpu1)/1e9/(t2-t1):.3f} rssMiB={memory} restoreSeconds={time.monotonic()-start:.2f} {first} | {last}", flush=True)
    finally:
        if client is not None:
            client.close()
        server.close(stop=True)


if __name__ == "__main__":
    main()
