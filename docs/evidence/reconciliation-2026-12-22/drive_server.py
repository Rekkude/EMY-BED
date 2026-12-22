#!/usr/bin/env python3
"""Minimal server console driver for EMY-BED lab smoke tests. QA only."""
import argparse, pathlib, queue, re, subprocess, sys, threading, time

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lab", required=True)
    ap.add_argument("--jar", required=True)
    ap.add_argument("--xmx", default="1200m")
    ap.add_argument("--script", required=True, help="File with lines: WAIT <regex> | SEND <command> | SLEEP <seconds>")
    ap.add_argument("--log", required=True)
    a = ap.parse_args()
    lab = pathlib.Path(a.lab)
    out = open(a.log, "w", encoding="utf-8", errors="replace")
    p = subprocess.Popen(["java", "-Xms256m", "-Xmx" + a.xmx, "-jar", a.jar, "--nogui"],
                         cwd=str(lab), stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                         stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", bufsize=1)
    lines, lock = [], threading.Lock()
    def reader():
        for line in p.stdout:
            with lock:
                lines.append(line.rstrip("\n"))
            out.write(line); out.flush()
    t = threading.Thread(target=reader, daemon=True); t.start()
    status = 0
    def wait(regex, timeout):
        end = time.time() + timeout
        pat = re.compile(regex)
        seen = 0
        while time.time() < end:
            with lock:
                cur = len(lines)
                for i in range(seen, cur):
                    if pat.search(lines[i]):
                        return lines[i]
                seen = cur
            if p.poll() is not None and seen >= cur:
                return None
            time.sleep(0.2)
        return None
    try:
        for raw in pathlib.Path(a.script).read_text().splitlines():
            raw = raw.strip()
            if not raw or raw.startswith("#"):
                continue
            cmd, _, arg = raw.partition(" ")
            if cmd == "WAIT":
                hit = wait(arg, 120)
                print(("WAIT OK  " if hit else "WAIT FAIL ") + arg, flush=True)
                if not hit:
                    status = 2
                    break
            elif cmd == "SEND":
                print("SEND " + arg, flush=True)
                p.stdin.write(arg + "\n"); p.stdin.flush()
            elif cmd == "SLEEP":
                time.sleep(float(arg))
        else:
            p.stdin.write("stop\n"); p.stdin.flush()
    finally:
        try:
            p.wait(timeout=90)
        except subprocess.TimeoutExpired:
            p.kill(); status = 3
        t.join(timeout=5); out.close()
    print("exit code", p.returncode, "status", status, flush=True)
    sys.exit(status or (0 if p.returncode == 0 else 4))

if __name__ == "__main__":
    main()
