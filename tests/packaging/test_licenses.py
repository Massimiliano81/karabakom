# SPDX-License-Identifier: Apache-2.0
"""Offline notice coverage and the admitted BIAN export boundary."""
import io
import unittest
from zipfile import ZipFile

import licenses


class NoticeTests(unittest.TestCase):
    def test_explicit_shared_text(self):
        _, kit = licenses.notices()
        self.assertIn("licenses/mcp.txt", licenses.notice_files("mcp-core-2.2.0.jar", ["MIT License"], kit))
        del kit["licenses/mcp.txt"]
        with self.assertRaises(ValueError):
            licenses.notice_files("mcp-core-2.2.0.jar", ["MIT License"], kit)

    def test_unknown_terms_need_review(self):
        _, kit = licenses.notices()
        for terms in ([], ["MIT"], ["Apache-2.0", "Unknown"], ["Apache 1.1"]):
            with self.assertRaises(ValueError):
                licenses.notice_files("other.jar", terms, kit)

    def test_preserve_embedded_notice_and_license(self):
        paths = ["dependencies/sample.jar/LICENSE", "dependencies/sample.jar/NOTICE"]
        self.assertEqual(paths, licenses.notice_files("sample.jar", ["MIT"], dict.fromkeys(paths, b"text")))

    def test_bian_scope_and_modified_metadata(self):
        _, kit = licenses.notices()
        base = licenses.ROOT / "ontology/karabakom-ontology-bian/src/main/resources"
        for change in ("", "extra.yaml", "README.md"):
            with self.subTest(change=change), ZipFile(io.BytesIO(), "w") as archive:
                for file in (base / "external/bian").rglob("*"):
                    if file.is_file():
                        archive.writestr(file.relative_to(base).as_posix(),
                                         b"changed" if file.name == change else file.read_bytes())
                if change == "extra.yaml":
                    archive.writestr("external/bian/extra.yaml", b"unlisted")
                if change:
                    with self.assertRaises(ValueError):
                        licenses.verify_bian(archive, kit)
                else:
                    licenses.verify_bian(archive, kit)
