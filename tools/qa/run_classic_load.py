"""Measure progressive active CLASSIC arenas, two protocol clients per arena."""
import argparse
import json
import pathlib
import re
import subprocess
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from run_classic_recovery import Process, ROOT, CLIENT

LAB = ROOT / "build" / "classic-load-lab"


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--seconds',type=int,default=90)
    parser.add_argument('--label',default='preview')
    parser.add_argument('--arenas',default='1,2,4,8')
    args=parser.parse_args()
    if args.seconds<30 or args.seconds>3600: raise ValueError('Duration 30-3600 seconds')
    stages=[int(n) for n in args.arenas.split(',')]
    if any(n not in (1,2,4,8) for n in stages): raise ValueError('Supported arena counts: 1,2,4,8')
    report=[]
    properties = (LAB / "server.properties").read_text()
    if not re.search(r"^server-ip=127\.0\.0\.1$", properties, re.M) or not re.search(r"^server-port=25580$", properties, re.M):
        raise RuntimeError("Expected isolated lab on localhost:25580")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"], LAB, "load-"+args.label+"-server", LAB)
    client = None
    try:
        start_time=time.monotonic()
        server.until("Done (", timeout=120)
        startup=time.monotonic()-start_time
        root = LAB / "plugins" / "RECODEX_BedWars"
        arenas = root / "arenas"
        for n in range(1, 9):
            if not (arenas / f"load{n}.yml").exists():
                server.send(f"bed studio classic load{n} 2")
                server.until(f"Arena lista: /rx join load{n}")
        for n in stages:
            client = Process(["node", str(CLIENT / "classic_load.cjs"), str(n), str(args.seconds)], CLIENT, f"{args.label}-clients-{n}", LAB)
            client.until("STAGE_READY", timeout=60, server=server)
            server.send("rxqa loadsample")
            first = server.until("QA_LOAD")
            t1 = time.monotonic()
            samples=[first]
            while time.monotonic()-t1<args.seconds-15:
                time.sleep(10)
                server.send("rxqa loadsample")
                samples.append(server.until("QA_LOAD"))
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
            row={'arenas':n,'seconds':args.seconds,'startupSeconds':startup,'cpuCores':(cpu2-cpu1)/1e9/(t2-t1),'rssMiB':float(memory),'restoreSeconds':time.monotonic()-start,'samples':samples+[last]}
            report.append(row)
            (LAB/(args.label+'-load.json')).write_text(json.dumps(report,indent=2))
            print(f"STAGE {n} cpuCores={(cpu2-cpu1)/1e9/(t2-t1):.3f} rssMiB={memory} restoreSeconds={time.monotonic()-start:.2f} {first} | {last}", flush=True)
    finally:
        if client is not None:
            client.close()
        server.close(stop=True)


if __name__ == "__main__":
    main()
