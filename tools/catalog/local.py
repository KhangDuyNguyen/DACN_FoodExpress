"""Provision only the dedicated Goal 3 Docker Desktop instance, never a supplied DB URL."""
import argparse
import json
import secrets
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

from check_assets import ART, STORES, validate

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "tools/handover"))
from prepare_migrations import prepare

def select_fixture(cp2, v1=False):
    global NAME, VOLUME, PORT, PRIVATE, DB_ENV, ID, LABEL, SCOPE, CATALOG
    ensure(not (cp2 and v1), "Choose one isolated fixture")
    if v1:
        NAME, PORT, SCOPE = "foodexpress-goal3-v1", "13329", "goal3-v1-isolated"
        folder, fixture = "v1", "catalog.json"
    elif cp2:
        NAME, PORT, SCOPE = "foodexpress-goal3-cp2", "13328", "goal3-cp2-isolated"
        folder, fixture = "cp2", "catalog.cp2.json"
    else:
        NAME, PORT, SCOPE = "foodexpress-goal3-catalog", "13327", "goal3-isolated"
        folder, fixture = "", "catalog.cp1.json"
    VOLUME = NAME + "-data"
    PRIVATE = Path("D:/FoodExpress_Private/deployment/goal3") / folder
    DB_ENV = PRIVATE / "db.env"
    ID = PRIVATE / "mysql.id"
    LABEL = "foodexpress.scope=" + SCOPE
    CATALOG = HERE / fixture


DOCKER = ["docker", "--context", "desktop-linux"]


def ensure(condition, message):
    if not condition:
        raise SystemExit(message)


def docker(*args, check=True):
    result = subprocess.run([*DOCKER, *args], capture_output=True)
    if check:
        ensure(result.returncode == 0, f"Docker {args[0]} failed. Inspect local setup privately.")
    return result.stdout.decode("utf-8").strip()


def create():
    ensure(not DB_ENV.exists() and not ID.exists(), "Private DB files exist; refusing overwrite.")
    ensure(NAME not in docker("container", "ls", "-a", "--format", "{{.Names}}").splitlines(), "Container already exists")
    ensure(VOLUME not in docker("volume", "ls", "-q").splitlines(), "Volume already exists")
    ensure(docker("context", "inspect", "desktop-linux", "--format", "{{.Endpoints.docker.Host}}").startswith("npipe://"),
           "Local Docker Desktop required")
    docker("image", "inspect", "mysql:8.4", "--format", "{{.Id}}")
    PRIVATE.mkdir(mode=0o700, parents=True, exist_ok=True)
    with DB_ENV.open("x", encoding="ascii") as output:
        output.write("MYSQL_USER=goal3app\nMYSQL_DATABASE=fooddelivery\n")
        for key in ["MYSQL_ROOT_PASSWORD", "MYSQL_PASSWORD"]:
            output.write(f"{key}={secrets.token_hex(32)}\n")
    docker("volume", "create", "--label", LABEL, VOLUME)
    cid = docker("run", "-d", "--pull=never", "--name", NAME, "--label", LABEL, "--env-file", str(DB_ENV),
                 "-p", f"127.0.0.1:{PORT}:3306", "--mount", f"source={VOLUME},target=/var/lib/mysql",
                 "mysql:8.4", "--default-time-zone=+07:00", "--event-scheduler=OFF", "--mysqlx=OFF")
    with ID.open("x", encoding="ascii") as output:
        output.write(cid)
    for _ in range(90):
        if docker("exec", cid, "sh", "-c", 'MYSQL_PWD="$MYSQL_PASSWORD" mysqladmin -u goal3app ping -h127.0.0.1 --silent', check=False) == "mysqld is alive":
            return
        time.sleep(1)
    raise SystemExit("MySQL startup timeout. Retained dedicated container.")


def guard():
    cid = ID.read_text(encoding="ascii").strip()
    settings = json.loads(docker("container", "inspect", NAME))[0]
    volumes = [v["Name"] for v in settings["Mounts"] if v["Destination"] == "/var/lib/mysql"]
    ensure(settings["Id"] == cid and settings["Config"]["Labels"].get("foodexpress.scope") == SCOPE
           and settings["NetworkSettings"]["Ports"]["3306/tcp"] == [{"HostIp": "127.0.0.1", "HostPort": PORT}]
           and settings["State"]["Running"] and volumes == [VOLUME]
           and docker("context", "inspect", "desktop-linux", "--format", "{{.Endpoints.docker.Host}}").startswith("npipe://"),
           "Expected dedicated Goal 3 MySQL instance")
    return settings["Config"]["Hostname"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["init", "plan", "apply", "verify"])
    fixture = parser.add_mutually_exclusive_group()
    fixture.add_argument("--v1", action="store_true", help="Isolated V1, requires 16 verified migrations and Pillow")
    fixture.add_argument("--cp2", action="store_true", help="Use separate CP2 local volume, port and private directory")
    parser.add_argument("--jar", type=Path, default=ROOT / "backend/target/food-delivery-backend-0.0.1-SNAPSHOT.jar")
    args = parser.parse_args()
    select_fixture(args.cp2, args.v1)
    validate(STORES, ART, decode=args.v1, require_approved=args.v1)
    if (args.cp2 or args.v1) and args.action == "init" and not ID.exists():
        ensure(not PRIVATE.exists() or not any(PRIVATE.iterdir()), "Fixture private directory already in use")
    # Never start a DB until the team's existing verifier approves the complete source.
    resources = prepare(ROOT / "backend/src/main/resources/db/migration", legacy=not args.v1, v1=args.v1)
    ensure(len(resources) == (16 if args.v1 else 15), "Verified migration set does not match selected fixture")
    if args.v1:
        ensure("V20261215_01__routing_quota.sql" in resources, "Missing verified routing quota migration")
    with tempfile.TemporaryDirectory(prefix="goal3-flyway-") as temp:
        lib = Path(temp, "lib")
        lib.mkdir()
        with zipfile.ZipFile(args.jar) as jar:
            for name in jar.namelist():
                if name.startswith("BOOT-INF/lib/") and name.endswith(".jar"):
                    (lib / Path(name).name).write_bytes(jar.read(name))
        locations = Path(temp, "migrations")
        locations.mkdir()
        for name, data in resources.items():
            (locations / name).write_bytes(data)
        if args.action == "init" and not ID.exists():
            create()
        hostname = guard()
        run = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", str(lib / "*"), str(HERE / "Catalog.java"),
                              args.action, hostname, str(locations), str(PRIVATE), str(CATALOG), PORT],
                             capture_output=True)
        output = run.stdout.decode("utf-8", "replace")
        print("\n".join(line for line in output.splitlines() if line.startswith("Goal3 ")))
        if run.returncode:
            errors = run.stderr.decode("utf-8", "replace")
            for line in errors.splitlines():
                if "Catalog.java:" in line or "Exception in thread" in line:
                    print(line.split(": ")[0][:120])
            raise SystemExit("Stopped. No raw JDBC credentials or query details printed.")


if __name__ == "__main__":
    main()