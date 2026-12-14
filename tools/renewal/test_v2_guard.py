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
