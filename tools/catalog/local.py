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

def select_fixture(cp2):
    global NAME, VOLUME, PORT, PRIVATE, DB_ENV, ID, LABEL, SCOPE, CATALOG
    NAME = "foodexpress-goal3-cp2" if cp2 else "foodexpress-goal3-catalog"
    VOLUME = NAME + "-data"
    PORT = "13328" if cp2 else "13327"
    PRIVATE = Path("D:/FoodExpress_Private/deployment/goal3")
    if cp2:
        PRIVATE = PRIVATE / "cp2"
    DB_ENV = PRIVATE / "db.env"
    ID = PRIVATE / "mysql.id"
    SCOPE = "goal3-cp2-isolated" if cp2 else "goal3-isolated"
    LABEL = "foodexpress.scope=" + SCOPE
    CATALOG = HERE / ("catalog.json" if cp2 else "catalog.cp1.json")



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
    parser.add_argument("--cp2", action="store_true", help="Use separate CP2 local volume, port and private directory")
    parser.add_argument("--jar", type=Path, default=ROOT / "backend/target/food-delivery-backend-0.0.1-SNAPSHOT.jar")
    args = parser.parse_args()
    select_fixture(args.cp2)
    validate(STORES, ART)
    if args.cp2 and args.action == "init" and not ID.exists():
        ensure(not PRIVATE.exists() or not any(PRIVATE.iterdir()), "CP2 private directory already in use")
    resources = prepare(ROOT / "backend/src/main/resources/db/migration")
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