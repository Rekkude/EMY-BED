#!/usr/bin/env python3
"""EMY-BED Development Lab runner.
Collects real environment metadata, runs unit/security/pack tests,
optionally compiles a target API JAR, and writes build/dev-lab-report.json.
"""
import argparse, datetime, json, pathlib, platform, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
BUILD = ROOT / "build"

def cmd_out(cmd):
    try:
        p = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True, timeout=30)
        return (p.stdout + p.stderr).strip().splitlines()[0] if (p.stdout + p.stderr).strip() else ""
    except Exception as e:
        return f"ERROR: {e}"

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--version", default="1.21.4", help="Target Spigot API version to compile")
    ap.add_argument("--offline", action="store_true")
    args = ap.parse_args()

    BUILD.mkdir(exist_ok=True)
    build_cmd = [sys.executable, str(ROOT / "tools/build.py"), "--version", args.version]
    if args.offline:
        build_cmd.append("--offline")

    started = datetime.datetime.now(datetime.timezone.utc).isoformat()
    proc = subprocess.run(build_cmd, cwd=ROOT, capture_output=True, text=True)
    finished = datetime.datetime.now(datetime.timezone.utc).isoformat()

    report = {
        "started_utc": started,
        "finished_utc": finished,
        "git_head": cmd_out(["git", "rev-parse", "HEAD"]),
        "git_branch": cmd_out(["git", "rev-parse", "--abbrev-ref", "HEAD"]),
        "platform": platform.platform(),
        "python": sys.version.split()[0],
        "java": cmd_out(["java", "-version"]),
        "target_api": args.version,
        "exit_code": proc.returncode,
        "stdout": proc.stdout.strip().splitlines(),
        "stderr": proc.stderr.strip().splitlines(),
    }
    out_path = BUILD / "dev-lab-report.json"
    out_path.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(proc.stdout, end="")
    if proc.stderr:
        print(proc.stderr, file=sys.stderr, end="")
    print(f"Dev Lab report: {out_path}")
    sys.exit(proc.returncode)

if __name__ == "__main__":
    main()
