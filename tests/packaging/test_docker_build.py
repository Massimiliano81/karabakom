# SPDX-License-Identifier: Apache-2.0
"""Exercise the POSIX build without Maven, Flutter, a registry or a Docker daemon."""
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


@unittest.skipUnless(os.name == "posix", "POSIX image build")
class DockerBuild(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory(prefix="image build ")
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        for name in ("infrastructure/docker/build.sh", "infrastructure/docker/Dockerfile",
                     "infrastructure/docker/entrypoint.sh", "tests/packaging/licenses.py",
                     "tests/packaging/reactor_artifacts.py"):
            target = self.root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / name, target)
        (self.root / "frontend").mkdir()
        (self.root / "server.jar").write_bytes(b"server")
        (self.root / ".env").write_text("private")
        self.bin = self.root / "bin"
        self.bin.mkdir()
        self.command("mvn", 'test "$*" = "-B -DskipTests clean package"')
        self.command("docker", """
test "$1" = build
test "$2" = -f
test "$4" = -t
test -s "$3"
printf '%s' "$5" > image-tag
cp -R "$6" inspected
""")
        # Replace only the upstream inventory, leaving assembly and byte checks intact.
        (self.root / "tests/packaging/fixture.py").write_text("""
import licenses
licenses.notices = lambda: ({}, {"NOTICE": b"notice"})
licenses.inventory = lambda: {}
licenses.verify_jars = lambda *_: {"server.jar": licenses.ROOT / "server.jar"}
licenses.dependencies = lambda *_: None
licenses.semantic_manifest = lambda *_: b"{}"
licenses.main()
""")
        self.command("python3", 'shift; exec "$PYTHON" tests/packaging/fixture.py "$@"')

    def command(self, name, body):
        path = self.bin / name
        path.write_text("#!/bin/sh\nset -eu\n" + body + "\n")
        path.chmod(0o700)

    def build(self, *args, success=True):
        env = dict(os.environ, PATH=str(self.bin) + os.pathsep + os.environ["PATH"],
                   PYTHON=sys.executable, TMPDIR=str(self.root), JAVA_HOME="/unused")
        result = subprocess.run(["sh", "infrastructure/docker/build.sh", *args],
                                cwd=self.root, env=env, capture_output=True, text=True)
        self.assertEqual(result.returncode == 0, success, result.stderr)
        self.assertFalse(list(self.root.glob("tmp.*")))
        self.assertEqual((self.root / "inspected").exists(), success)
        return self.root / "inspected/infrastructure/docker/payload"

    def test_headless(self):
        self.command("flutter", "exit 1")
        payload = self.build()
        self.assertEqual((self.root / "image-tag").read_text(), "karabakom:local")
        self.assertEqual((payload / "lib/server.jar").read_bytes(), b"server")
        self.assertEqual((payload / "notices/NOTICE").read_bytes(), b"notice")
        self.assertFalse((payload / "studio").exists())
        self.assertFalse((self.root / "inspected/.env").exists())

    def test_studio(self):
        self.command("flutter", """
case "$*" in
    "pub get --enforce-lockfile") touch resolved ;;
    "build web --release --no-pub --base-href /studio/ --no-web-resources-cdn")
        test -f resolved
        mkdir -p build/web/assets
        echo Flutter > build/web/assets/NOTICES
        echo Studio > build/web/index.html
        echo bootstrap > build/web/flutter_bootstrap.js
        echo auth > build/web/auth.html
        echo script > build/web/auth.js
        echo app > build/web/main.dart.js ;;
    *) exit 1 ;;
esac
""")
        payload = self.build("--with-studio", "karabakom:studio")
        self.assertEqual((self.root / "image-tag").read_text(), "karabakom:studio")
        self.assertTrue((payload / "studio/index.html").is_file())
        self.assertEqual((payload / "notices/Studio-NOTICES").read_text(), "Flutter\n")

        (payload / "studio/auth.js").write_text("different")
        result = subprocess.run([sys.executable, "tests/packaging/fixture.py", "--studio",
                                 "--payload", payload], cwd=self.root, capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Licensing review required: auth.js", result.stderr)

    def test_missing_or_empty_auth_files_prevent_image_creation(self):
        self.command("flutter", """
mkdir -p build/web/assets
echo Flutter > build/web/assets/NOTICES
for f in index.html flutter_bootstrap.js main.dart.js; do echo present > "build/web/$f"; done
""")
        web = self.root / "frontend/build/web"
        self.build("--with-studio", success=False)
        (web / "auth.html").write_text("auth")
        (web / "auth.js").touch()
        self.build("--with-studio", success=False)
        (web / "auth.js").write_text("script")
        (web / "auth.html").unlink()
        self.build("--with-studio", success=False)

    def test_incomplete_web_build_and_link_are_rejected(self):
        self.command("flutter", "mkdir -p build/web/assets; echo Flutter > build/web/assets/NOTICES")
        self.build("--with-studio", success=False)
        web = self.root / "frontend/build/web"
        (web / "index.html").write_text("Studio")
        (web / "flutter_bootstrap.js").write_text("bootstrap")
        (web / "main.dart.js").symlink_to(self.root / ".env")
        self.build("--with-studio", success=False)

    def test_invalid_option_or_failed_package_never_builds_image(self):
        self.build("--unknown", success=False)
        self.command("mvn", "exit 1")
        self.build(success=False)


if __name__ == "__main__":
    unittest.main()
