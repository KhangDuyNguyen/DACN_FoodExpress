"""Offline-testable adapter for renew_certificate_04. Import only on approved hosts."""
import json
import re
from pathlib import Path

ROOT = Path("/srv/foodexpress-deploy")
PRIVATE = Path("/srv/foodexpress-private")
PROJECT = "foodexpress-vps"
WEB = "foodexpress-web:final-review-v2"
LABEL = "com.docker.compose."
PORTS = {("80/tcp", "", "80"), ("443/tcp", "", "443"), ("80/tcp", "127.0.0.1", "18080")}
MOUNTS = {
    "/etc/letsencrypt": PRIVATE / "tls",
    "/var/www/acme": PRIVATE / "acme-webroot",
    "/etc/nginx/conf.d/default.conf": ROOT / "deploy/nginx/https.conf",
}


def require(condition, reason):
    if not condition:
        raise RuntimeError(reason)


def validate(containers, manifest, gate):
    require(len(containers) == 1, "Expected exactly one Web container")
    x = containers[0]
    labels = x["Config"]["Labels"]
    require(labels[LABEL+"project"] == PROJECT and labels[LABEL+"service"] == "web"
            and labels[LABEL+"project.working_dir"] == str(ROOT), "Unexpected project")
    require(x["State"]["Running"] and x["State"]["Health"]["Status"] == "healthy", "Not healthy")
    image = manifest["verified"][WEB]
    require(re.fullmatch(r"sha256:[0-9a-f]{64}", image) and image == x["Image"], "Wrong Web image")
    require(gate["userAuthorizedPublicCutover"] is True and gate["knownP0Count"] == 0, "Release blocked")
    bindings = {(k, b.get("HostIp", ""), b["HostPort"])
                for k, values in x["HostConfig"]["PortBindings"].items() for b in values or []}
    require(bindings == PORTS, "Unexpected port config")
    live = {(k, b["HostIp"], b["HostPort"])
            for k, values in x["NetworkSettings"]["Ports"].items() for b in values or []}
    require({(k, "" if ip in ("0.0.0.0", "::") else ip, port) for k, ip, port in live} == PORTS,
            "Unexpected published ports")
    for dest, source in MOUNTS.items():
        found = [m for m in x["Mounts"] if m["Destination"] == dest]
        require(len(found) == 1 and found[0]["Type"] == "bind" and found[0]["RW"] is False
                and found[0]["Source"] == str(source), "Unexpected mount " + dest)
    return x


def guard(service):
    # deploylib is supplied by the existing controlled deployment only.
    from deploylib import host_guard, command
    require(service == "web" and __debug__, "Renewal requires Web and standard Python mode")
    host_guard()
    ids = command(["docker", "ps", "-q", "--filter", "label="+LABEL+"project="+PROJECT,
                   "--filter", "label="+LABEL+"service=web"]).decode().split()
    require(len(ids) == 1, "Ambiguous Web")
    reports = ROOT / "reports"
    return validate(json.loads(command(["docker", "inspect", ids[0]])),
                    json.loads((reports / "v2-images.json").read_text()),
                    json.loads((reports / "PUBLIC_SECURITY_GATE_04.json").read_text()))


def verify_renewal(returncode, changed, dry_run):
    require(returncode == 0, "Certbot failed, do not reload")
    require(not (dry_run and changed), "Unexpected certificate change during dry-run")
    return changed
