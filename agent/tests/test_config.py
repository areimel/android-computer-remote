import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from couch_remote_agent import auth, config


class ConfigTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path = Path(tmp.name) / "couch-remote" / "config.json"

    def test_first_run_creates_private_file_and_is_stable(self):
        first = config.load_or_create(self.path)
        self.assertEqual(self.path.stat().st_mode & 0o777, 0o600)
        self.assertEqual(self.path.parent.stat().st_mode & 0o777, 0o700)
        self.assertEqual(os.listdir(self.path.parent), ["config.json"])
        self.assertEqual((first.port, first.bind), (47600, "0.0.0.0"))
        self.assertTrue(auth.is_valid_token(first.token))
        self.assertEqual([s.name for s in first.shortcuts][:3], ["browser", "youtube", "files"])
        self.assertEqual(config.load_or_create(self.path), first)

    def test_default_shortcuts_follow_installed_programs(self):
        with mock.patch("shutil.which", return_value=None):
            found = config.default_shortcuts()
        self.assertEqual(found[0]["command"], ["xdg-open", "https://duckduckgo.com"])
        self.assertNotIn("kodi", [s["name"] for s in found])
        with mock.patch("shutil.which", side_effect=lambda n: n if n in ("chromium", "kodi") else None):
            found = config.default_shortcuts()
        self.assertEqual(found[0]["command"], ["chromium"])
        self.assertEqual(found[-1]["command"], ["kodi"])

    def test_xdg_config_home(self):
        with mock.patch.dict(os.environ, {"XDG_CONFIG_HOME": "/x"}):
            self.assertEqual(config.default_path(), Path("/x/couch-remote/config.json"))

    def test_broken_config_is_reported_and_left_alone(self):
        good = {"port": 47600, "bind": "0.0.0.0", "token": "K7QM2XPDR4TNW9HB", "shortcuts": []}
        shortcut = {"name": "a", "label": "A", "command": ["a"]}
        broken = ["{", "[]"] + [json.dumps({**good, **change}) for change in (
            {"token": "short"}, {"token": None}, {"port": "47600"}, {"port": True}, {"bind": ""},
            {"shortcuts": {}}, {"shortcuts": [shortcut, shortcut]},
            {"shortcuts": [{**shortcut, "name": "Bad Name"}]},
            {"shortcuts": [{**shortcut, "command": []}]},
            {"shortcuts": [{**shortcut, "command": "firefox"}]},
            {"shortcuts": [{**shortcut, "command": [1]}]},
            {"shortcuts": [{**shortcut, "label": ""}]},
        )]
        self.path.parent.mkdir()
        for text in broken:
            with self.subTest(text=text):
                self.path.write_text(text)
                with self.assertRaisesRegex(config.ConfigError, "config.json"):
                    config.load_or_create(self.path)
                self.assertEqual(self.path.read_text(), text)

    def test_loose_permissions_are_tightened(self):
        config.load_or_create(self.path)
        self.path.chmod(0o644)
        config.load_or_create(self.path)
        self.assertEqual(self.path.stat().st_mode & 0o777, 0o600)


if __name__ == "__main__":
    unittest.main()
