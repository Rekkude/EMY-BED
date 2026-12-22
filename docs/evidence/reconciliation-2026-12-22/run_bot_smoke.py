#!/usr/bin/env python3
"""QA-only: start Purpur lab headless, run bot_smoke.cjs, then stop the server cleanly."""
import pathlib, subprocess, sys, threading, time

LAB = pathlib.Path(sys.argv[1]); CLIENT = pathlib.Path(sys.argv[2]); JAR = sys.argv[3]; LOG = pathlib.Path(sys.argv[4])
server = subprocess.Popen(["java", "-Xms256m", "-Xmx1200m", "-jar", JAR, "--nogui"], cwd=str(LAB),
                          stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          text=True, encoding="utf-8", errors="replace")
lines = []
def read():
    with LOG.open("w", encoding="utf-8", errors="replace") as f:
        for line in server.stdout:
            lines.append(line.rstrip()); f.write(line); f.flush()
threading.Thread(target=read, daemon=True).start()
def wait(sub, t):
    end = time.time() + t
    while time.time() < end:
        if any(sub in l for l in lines): return True
        time.sleep(0.2)
    return False
rc = 0
try:
    if not wait("Done (", 120): print("SERVER_FAIL"); rc = 2
    else:
        p = subprocess.Popen(["node", "bot_smoke.cjs"], cwd=str(CLIENT), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
        out, _ = p.communicate(timeout=180)
        print(out, flush=True)
        rc = 0 if "QA_BOT_SMOKE_OK" in out else 1
finally:
    try:
        server.stdin.write("stop\n"); server.stdin.flush(); server.wait(timeout=90)
    except Exception:
        server.kill()
print("status", rc, "server exit", server.returncode, flush=True)
sys.exit(rc)
