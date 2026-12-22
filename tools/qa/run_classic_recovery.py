"""Exercise CLASSIC reconnect and process-kill recovery in a dedicated disposable lab."""
import argparse
import pathlib
import queue
import subprocess
import threading
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
LAB = ROOT / "build" / "classic-recovery-lab"
CLIENT = ROOT / "build" / "client-qa"


class Process:
    def __init__(self, args, cwd, name, log_dir=LAB, env=None):
        self.lines = queue.Queue()
        self.proc = subprocess.Popen(
            args, cwd=cwd, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", env=env
        )
        threading.Thread(target=self.read, args=(log_dir / (name + '.log'),), daemon=True).start()

    def read(self, path):
        with path.open("w", encoding="utf-8") as log:
            for line in self.proc.stdout:
                log.write(line)
                log.flush()
                self.lines.put(line.strip())

    def send(self, command):
        self.proc.stdin.write(command + "\n")
        self.proc.stdin.flush()

    def until(self, marker, timeout=45, server=None):
        end = time.monotonic() + timeout
        while time.monotonic() < end:
            try:
                line = self.lines.get(timeout=1)
            except queue.Empty:
                if self.proc.poll() is not None:
                    break
                continue
            if server is not None:
                print(line, flush=True)
                if line.startswith("QA_CMD "):
                    server.send(line.removeprefix("QA_CMD "))
            if marker in line:
                return line
        raise RuntimeError("Marker missing: " + marker)

    def close(self, stop=False):
        if self.proc.poll() is not None:
            return
        if stop:
            try:
                self.send("stop")
                self.proc.wait(timeout=25)
                return
            except (OSError, subprocess.TimeoutExpired):
                pass
        self.proc.kill()
        self.proc.wait(timeout=10)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--allow-process-kill", action="store_true", required=True)
    parser.add_argument("--simulate-torn-tail", action="store_true")
    args = parser.parse_args()
    properties = dict(line.split("=", 1) for line in
                      (LAB / "server.properties").read_text().splitlines()
                      if "=" in line and not line.startswith("#"))
    if properties.get("server-ip") != "127.0.0.1" or properties.get("server-port") != "25579":
        raise RuntimeError("Expected isolated localhost lab on port 25579")
    arena_dir = LAB / "plugins" / "RECODEX_BedWars" / "arenas"
    journal = arena_dir / "recovery.journal"
    sessions = arena_dir.parent / "sessions"
    processes = []
    server = None

    def launch(tag):
        proc = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"], LAB, tag)
        processes.append(proc)
        proc.until("Done (", timeout=100)
        return proc

    def client(phase):
        # Mineflayer is installed locally in build/client-qa.
        proc = Process(["node", str(CLIENT / "classic_recovery.cjs"), phase], CLIENT, "client-" + phase)
        processes.append(proc)
        return proc

    try:
        server = launch("original")
        if not (arena_dir / "recovery.yml").exists():
            server.send("bed studio classic recovery 2")
            server.until("Arena lista:")
        before = client("before")
        before.until("CRASH_READY", server=server)
        server.send("save-all flush")
        server.until("Saved the game")
        assert journal.is_file() and len(list(sessions.glob("*.yml"))) == 2
        rows = journal.read_text().splitlines()
        assert len(rows) == 8 and len(set(rows)) == 8
        server.close()
        before.close()
        if args.simulate_torn_tail:
            with journal.open("ab") as recovery_log:
                recovery_log.write(b"999999,121,0")
        server = launch("restart")
        assert not journal.exists()
        for row in rows:
            server.send("rxqa recoverycheck " + row.replace(",", " "))
            server.until("QA_CLASSIC_CLEAN")
        for coordinates in ("-20 121 42 FOOT", "-20 121 41 HEAD"):
            server.send("rxqa recoverycheck " + coordinates)
            server.until("QA_CLASSIC_CLEAN")
        after = client("after")
        after.until("PASS crash originals", server=server)
        assert after.proc.wait(timeout=10) == 0
        assert not list(sessions.glob("*.yml"))
        print("PASS abrupt restart clears journal and restores two player snapshots", flush=True)
        expiry = client("expiry")
        expiry.until("PASS reconnect expiry", timeout=70, server=server)
        assert expiry.proc.wait(timeout=10) == 0
    finally:
        if server is not None:
            server.close(stop=True)
        for proc in processes:
            proc.close()


if __name__ == "__main__":
    main()
