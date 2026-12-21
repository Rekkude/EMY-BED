"""Run classic_endgame.cjs against the existing isolated Purpur recovery fixture."""
from run_classic_recovery import CLIENT, LAB, Process


def main():
    properties = (LAB / "server.properties").read_text().splitlines()
    if "server-ip=127.0.0.1" not in properties or "server-port=25579" not in properties:
        raise RuntimeError("Expected isolated recovery fixture on localhost:25579")
    server = Process(["java", "-Xms384m", "-Xmx1400m", "-jar", "purpur.jar", "--nogui"],
                     LAB, "endgame-server")
    try:
        print(server.until("Done (", 60), flush=True)
        client = Process(["node", "classic_endgame.cjs"], CLIENT, "endgame-client")
        try:
            client.until("QA_PASS_ENDGAME", 65, server)
            for x, z, part in [(20, -42, "FOOT"), (20, -41, "HEAD"),
                               (-20, 42, "FOOT"), (-20, 41, "HEAD")]:
                server.send(f"rxqa recoverycheck {x} 121 {z} {part}")
                print(server.until("QA_CLASSIC_CLEAN", 8), flush=True)
        finally:
            client.close()
    finally:
        server.close(stop=True)


if __name__ == "__main__":
    main()
