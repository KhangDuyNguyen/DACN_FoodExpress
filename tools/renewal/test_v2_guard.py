import unittest
from v2_guard import LABEL, MOUNTS, PORTS, PROJECT, ROOT, WEB, validate, verify_renewal


class Renewal(unittest.TestCase):
    def setUp(self):
        digest = "sha256:" + "a" * 64
        self.manifest = {"verified": {WEB: digest}}
        self.gate = dict(userAuthorizedPublicCutover=True, knownP0Count=0)
        ports = {}
        for k, ip, port in PORTS:
            ports.setdefault(k, []).append(dict(HostIp=ip, HostPort=port))
        labels = {LABEL+"project": PROJECT, LABEL+"service": "web", LABEL+"project.working_dir": str(ROOT)}
        self.web = dict(Config=dict(Labels=labels), Image=digest, State=dict(Running=True, Health=dict(Status="healthy")),
                        HostConfig=dict(PortBindings=ports), NetworkSettings=dict(Ports=ports),
                        Mounts=[dict(Destination=d, Source=str(s), RW=False, Type="bind") for d,s in MOUNTS.items()])

    def test_release(self):
        self.assertIs(validate([self.web], self.manifest, self.gate), self.web)
        self.assertTrue(verify_renewal(0, True, False))
        self.assertFalse(verify_renewal(0, False, True))

    def test_ambiguous(self):
        for items in ([], [self.web, self.web]):
            with self.assertRaises(RuntimeError):
                validate(items, self.manifest, self.gate)

    def test_missing_manifest_or_old_image(self):
        with self.assertRaises(KeyError):
            validate([self.web], {}, self.gate)
        self.web["Image"] = "sha256:" + "b" * 64
        with self.assertRaises(RuntimeError):
            validate([self.web], self.manifest, self.gate)

    def test_mounts(self):
        for mount in self.web["Mounts"]:
            mount["RW"] = True
            with self.assertRaises(RuntimeError):
                validate([self.web], self.manifest, self.gate)
            mount["RW"] = False

    def test_failed_or_changed_dry_run(self):
        for status, changed in [(1, False), (1, True), (0, True)]:
            with self.assertRaises(RuntimeError):
                verify_renewal(status, changed, True)

    def test_wrong_directory(self):
        self.web["Config"]["Labels"][LABEL+"project.working_dir"] = "/tmp"
        with self.assertRaises(RuntimeError):
            validate([self.web], self.manifest, self.gate)


class PreviewGuard(unittest.TestCase):
    def setUp(self):
        import hashlib
        import json
        from v2_guard import PREVIEW_ROOT, OVERLAYS
        legacy = Renewal()
        legacy.setUp()
        self.gate = legacy.gate
        self.web = legacy.web
        labels = self.web["Config"]["Labels"]
        labels[LABEL+"project.working_dir"] = str(PREVIEW_ROOT)
        labels[LABEL+"project.config_files"] = ",".join(str(PREVIEW_ROOT / f) for f in OVERLAYS)
        self.web["Mounts"][-1]["Source"] = str(PREVIEW_ROOT / "deploy/nginx/https.conf")
        self.web["Config"]["Image"] = "foodexpress-web:team-preview-demo"
        images = {"web": {"tag": self.web["Config"]["Image"], "id": self.web["Image"]}}
        commit = "c" * 40
        self.raw = json.dumps(dict(commit=commit, images=images,
                                   cutover=dict(cutover=True, commit=commit, images=images))).encode()
        self.gate["releaseManifestSha256"] = hashlib.sha256(self.raw).hexdigest()

    def check(self):
        from v2_guard import validate_release
        return validate_release([self.web], self.raw, self.gate)

    def test_final_v1_requires_pinned_tag_and_last_overlay(self):
        import hashlib
        from v2_guard import PREVIEW_ROOT, manifest_file
        self.gate["releaseChannel"] = "final-v1"
        self.assertEqual(manifest_file(self.gate), "FINAL_RELEASE_MANIFEST.json")
        with self.assertRaises(RuntimeError):
            self.check()
        tag = "foodexpress-web:final-v1-" + "c" * 12
        config = self.web["Config"]
        self.raw = self.raw.replace(config["Image"].encode(), tag.encode())
        config["Image"] = tag
        self.gate["releaseManifestSha256"] = hashlib.sha256(self.raw).hexdigest()
        with self.assertRaises(RuntimeError):
            self.check()
        config["Labels"][LABEL+"project.config_files"] += "," + str(PREVIEW_ROOT / "compose.final-v1.yml")
        self.assertIs(self.check(), self.web)
        del self.gate["releaseChannel"]
        with self.assertRaises(RuntimeError):
            self.check()
        for channel in ("final-v1", "unknown"):
            with self.assertRaises(RuntimeError):
                manifest_file(dict(releaseChannel=channel))

    def test_reviewed_preview(self):
        self.assertIs(self.check(), self.web)

    def test_manifest_drift(self):
        self.raw += b" "
        with self.assertRaises(RuntimeError):
            self.check()

    def test_wrong_final_overlay(self):
        self.web["Config"]["Labels"][LABEL+"project.config_files"] += ",extra.yml"
        with self.assertRaises(RuntimeError):
            self.check()

    def test_stale_web(self):
        self.web["Image"] = "sha256:" + "b" * 64
        with self.assertRaises(RuntimeError):
            self.check()

    def test_mount_from_old_working_directory(self):
        self.web["Mounts"][-1]["Source"] = str(MOUNTS["/etc/nginx/conf.d/default.conf"])
        with self.assertRaises(RuntimeError):
            self.check()

    def test_release_not_approved(self):
        self.gate["userAuthorizedPublicCutover"] = False
        with self.assertRaises(RuntimeError):
            self.check()
