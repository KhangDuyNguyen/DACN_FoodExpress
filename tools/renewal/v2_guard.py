"""Offline-testable adapter for renew_certificate_04. Import only on approved hosts."""
import hashlib
import json
import re
from pathlib import PurePosixPath as Path
from pathlib import Path as HostPath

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


PREVIEW_ROOT = ROOT / "web-final-v2"
OVERLAYS = ("compose.yml", "compose.vps-private.yml", "compose.vps-fcm.yml",
            "compose.production.yml", "compose.vietmap.yml", "compose.haiku.yml",
            "compose.full04g.yml", "compose.review.yml", "compose.team-preview.yml")


def manifest_file(gate):
    channel = gate.get("releaseChannel", "team-preview")
    require(channel in ("team-preview", "final-v1"), "Unknown release channel")
    if channel == "final-v1":
        require("releaseManifestSha256" in gate, "Missing final manifest pin")
        return "FINAL_RELEASE_MANIFEST.json"
    return "TEAM_PREVIEW_MANIFEST.json"


def validate_release(containers, manifest_bytes, gate):
    """The operator pins the reviewed manifest in a separate trusted gate, never from Docker."""
    require(gate["releaseManifestSha256"] == hashlib.sha256(manifest_bytes).hexdigest(),
            "Release manifest drift")
    manifest = json.loads(manifest_bytes)
    cutover = manifest["cutover"]
    require(cutover["cutover"] is True and cutover["commit"] == manifest["commit"]
            and re.fullmatch(r"[0-9a-f]{40}", manifest["commit"]), "Unverified cutover")
    web = manifest["images"]["web"]
    require(web == cutover["images"]["web"] and web["tag"].startswith("foodexpress-web:"),
            "Unverified Web artifact")
    require(len(containers) == 1, "Expected exactly one Web container")
    config = containers[0]["Config"]
    require(config["Image"] == web["tag"], "Unexpected Web tag")
    files = config["Labels"][LABEL+"project.config_files"].split(",")
    overlays = OVERLAYS
    if manifest_file(gate) == "FINAL_RELEASE_MANIFEST.json":
        require(web["tag"] == "foodexpress-web:final-v1-" + manifest["commit"][:12],
                "Unexpected final tag")
        overlays += ("compose.final-v1.yml",)
    require(files == [str(PREVIEW_ROOT / name) for name in overlays], "Unexpected Compose overlays")
    mounts = {**MOUNTS, "/etc/nginx/conf.d/default.conf": PREVIEW_ROOT / "deploy/nginx/https.conf"}
    return _validate(containers, web["id"], gate, PREVIEW_ROOT, mounts)


def validate(containers, manifest, gate):
    return _validate(containers, manifest["verified"][WEB], gate, ROOT, MOUNTS)


def _validate(containers, image, gate, root, mounts):
    require(len(containers) == 1, "Expected exactly one Web container")
    x = containers[0]
    labels = x["Config"]["Labels"]
    require(labels[LABEL+"project"] == PROJECT and labels[LABEL+"service"] == "web"
            and labels[LABEL+"project.working_dir"] == str(root), "Unexpected project")
    require(x["State"]["Running"] and x["State"]["Health"]["Status"] == "healthy", "Not healthy")
    require(re.fullmatch(r"sha256:[0-9a-f]{64}", image) and image == x["Image"], "Wrong Web image")
    require(gate["userAuthorizedPublicCutover"] is True and gate["knownP0Count"] == 0, "Release blocked")
    bindings = {(k, b.get("HostIp", ""), b["HostPort"])
                for k, values in x["HostConfig"]["PortBindings"].items() for b in values or []}
    require(bindings == PORTS, "Unexpected port config")
    live = {(k, b["HostIp"], b["HostPort"])
            for k, values in x["NetworkSettings"]["Ports"].items() for b in values or []}
    require({(k, "" if ip in ("0.0.0.0", "::") else ip, port) for k, ip, port in live} == PORTS,
            "Unexpected published ports")
    for dest, source in mounts.items():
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
    reports = HostPath(ROOT / "reports")
    gate = json.loads((reports / "PUBLIC_SECURITY_GATE_04.json").read_text())
    containers = json.loads(command(["docker", "inspect", ids[0]]))
    name = manifest_file(gate)
    if "releaseManifestSha256" in gate:
        return validate_release(containers, (reports / name).read_bytes(), gate)
    return validate(containers, json.loads((reports / "v2-images.json").read_text()), gate)


def verify_renewal(returncode, changed, dry_run):
    require(returncode == 0, "Certbot failed, do not reload")
    require(not (dry_run and changed), "Unexpected certificate change during dry-run")
    return changed
