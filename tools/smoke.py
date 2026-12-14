"""Validate Nitro release logs or run a packaged dedicated-server smoke test in CI."""

import argparse
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import tempfile
import time
from urllib.request import urlretrieve


FAILURE = re.compile(r"\[.*?/FATAL\]|Mixin apply failed|MixinTransformerError|"
                     r"Crash report saved|Nitro: asynchronous JEI startup failed|Nitro: JEI runtime hand-off failed|"
                     r"Caught an error from mod plugin:[^\r\n]*\bjei:neoforge_gui\b|"
                     r"Failed to load level data or datapacks|Failed to encode packet 'clientbound/minecraft:update_recipes'")
MARKER = "Nitro diagnostics: "
SERVER_READY = MARKER + "Dedicated server started"
MENU = MARKER + "Main menu ready"
LOGIN = MARKER + "client login"
WORLD = MARKER + "World ready for input"
INVENTORY = MARKER + "inventory screen initialized"
RECIPE = MARKER + "JEI recipe screen initialized"
JEI = MARKER + "JEI ready"
LOGIN_CALLBACKS = MARKER + "Client login callbacks"
RECIPE_SYNC = MARKER + "Client recipe sync"
TERRAIN = MARKER + "First terrain render pass"


def fail_on_crash(log):
    match = FAILURE.search(log)
    if match:
        raise AssertionError(f"Found a crash or startup failure: {match.group()}")


def client(log, with_jei, world_phases):
    fail_on_crash(log)
    if MENU not in log:
        raise AssertionError("Start from the main menu before joining a world")
    # JEI may be ready before the first playable tick, so group events by login.
    sessions = log[log.index(MENU):].split(LOGIN)[1:]
    if len(sessions) < 2:
        raise AssertionError("Expected two playable world sessions")
    for index, session in enumerate(sessions, 1):
        if WORLD not in session:
            raise AssertionError(f"World {index} never reached the playable milestone")
        if INVENTORY not in session:
            raise AssertionError(f"World {index} did not initialize an inventory screen")
        if with_jei and (JEI not in session or RECIPE not in session):
            raise AssertionError(f"World {index} did not report JEI readiness and open a recipe")
        if world_phases:
            for phase in (LOGIN_CALLBACKS, RECIPE_SYNC, TERRAIN):
                if phase not in session:
                    raise AssertionError(f"World {index} did not report {phase.removeprefix(MARKER)}")
    if not with_jei and "Starting JEI (Nitro: async)" in log:
        raise AssertionError("The no-JEI test included JEI")
    print(f"Client log passed ({len(sessions)} world entries).")


def server(root, artifact, dependency, installer, timeout, accept_eula):
    if not accept_eula:
        raise ValueError("Confirm the Minecraft EULA before running a dedicated server")
    root.mkdir(parents=True, exist_ok=False)
    subprocess.run(["java", "-jar", str(installer.resolve()), "--installServer"],
                   cwd=root, check=True, timeout=240)
    mods = root / "mods"
    mods.mkdir(exist_ok=True)
    for mod in (artifact, dependency):
        shutil.copy2(mod, mods)
    (root / "eula.txt").write_text("eula=true\n", encoding="ascii")
    (root / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nlevel-type=minecraft:flat\n"
        "view-distance=3\nsimulation-distance=3\n", encoding="ascii")
    (root / "config").mkdir(exist_ok=True)
    (root / "config/nitro.properties").write_text("detailedDiagnostics=true\n", encoding="ascii")

    log_path = root / "smoke.log"
    with log_path.open("wb") as output:
        proc = subprocess.Popen(["bash", "run.sh", "nogui"], cwd=root, stdin=subprocess.PIPE,
                                stdout=output, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            deadline = time.monotonic() + timeout
            while time.monotonic() < deadline:
                log = log_path.read_text(encoding="utf-8", errors="replace")
                fail_on_crash(log)
                if SERVER_READY in log and "SERVER_DATA reload:" in log:
                    print("Dedicated server reached ready and reported data reload timings.")
                    break
                if proc.poll() is not None:
                    raise AssertionError(f"Dedicated server exited early ({proc.returncode})")
                time.sleep(.5)
            else:
                raise TimeoutError("Timed out waiting for server readiness and diagnostics")
            proc.stdin.write(b"stop\n")
            proc.stdin.flush()
            if proc.wait(timeout=45) != 0:
                raise AssertionError(f"Dedicated server exited with code {proc.returncode}")
            fail_on_crash(log_path.read_text(encoding="utf-8", errors="replace"))
        finally:
            if proc.poll() is None:
                os.killpg(proc.pid, signal.SIGTERM)
                try:
                    proc.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    os.killpg(proc.pid, signal.SIGKILL)
                    proc.wait()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="mode", required=True)
    check = commands.add_parser("client-log")
    check.add_argument("log", type=Path)
    check.add_argument("--jei", action="store_true")
    check.add_argument("--world-phases", action="store_true")
    launch = commands.add_parser("server")
    launch.add_argument("instance", type=Path)
    launch.add_argument("zambielib", type=Path)
    launch.add_argument("--accept-eula", action="store_true")
    launch.add_argument("--timeout", type=int, default=180)
    args = parser.parse_args()

    if args.mode == "client-log":
        client(args.log.read_text(encoding="utf-8", errors="replace"), args.jei, args.world_phases)
    else:
        if not args.accept_eula:
            parser.error("The dedicated-server test requires explicit Minecraft EULA acceptance")
        repo = Path(__file__).resolve().parent.parent
        release = json.loads((repo / "release.json").read_text(encoding="utf-8"))
        artifact = repo / release["files"][0]["jar"]
        neo = next(line.partition("=")[2] for line in (repo / "gradle.properties").read_text(
            encoding="utf-8").splitlines() if line.startswith("neo_version="))
        with tempfile.TemporaryDirectory(prefix="nitro-neo-") as temporary:
            installer = Path(temporary) / "installer.jar"
            urlretrieve(f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{neo}/"
                        f"neoforge-{neo}-installer.jar", installer)
            server(args.instance, artifact, args.zambielib, installer, args.timeout, args.accept_eula)


if __name__ == "__main__":
    main()
