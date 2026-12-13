import importlib.util
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from source.search_engine import export_bookmarks_html, parse_bookmarks_html, resolve_omnibox_input

HAS_CRYPTOGRAPHY = importlib.util.find_spec("cryptography") is not None
if HAS_CRYPTOGRAPHY:
    from database.db_manager import BrowserDatabase, WindowsCredentialVault


class TestNimactWindowsBrowser(unittest.TestCase):
    def test_url_and_search_resolution(self):
        self.assertEqual(resolve_omnibox_input("github.com", "google"), "https://github.com")
        self.assertEqual(resolve_omnibox_input("http://192.168.1.1", "google"), "http://192.168.1.1")
        self.assertEqual(
            resolve_omnibox_input("python browser", "duckduckgo"),
            "https://duckduckgo.com/?q=python+browser",
        )

    def test_bookmarks_html_roundtrip_helper(self):
        sample = [{"title": "Wikipedia", "url": "https://www.wikipedia.org"}]
        exported = export_bookmarks_html(sample)
        parsed = parse_bookmarks_html(exported)
        self.assertEqual(len(parsed), 1)
        self.assertEqual(parsed[0]["url"], "https://www.wikipedia.org")

    @unittest.skipUnless(HAS_CRYPTOGRAPHY, "cryptography package required for full SQLite + AES-GCM vault tests")
    def test_sqlite_vault_and_history(self):
        with tempfile.TemporaryDirectory() as tmp:
            db = BrowserDatabase(Path(tmp))
            try:
                self.assertTrue(db.toggle_bookmark("Wikipedia", "https://www.wikipedia.org"))
                self.assertTrue(db.is_bookmarked("https://www.wikipedia.org"))

                db.save_password("example.com", "https://example.com", "alice", "TopSecret#123")
                rows = db.get_passwords()
                self.assertEqual(len(rows), 1)
                self.assertNotEqual(rows[0]["encrypted_password"], "TopSecret#123")
                self.assertEqual(db.decrypt_password(rows[0]), "TopSecret#123")

                h, s = WindowsCredentialVault.hash_master_passphrase("Master123!")
                self.assertTrue(WindowsCredentialVault.verify_master_passphrase("Master123!", h, s))
                self.assertFalse(WindowsCredentialVault.verify_master_passphrase("Wrong", h, s))

                db.record_visit("YouTube", "https://www.youtube.com")
                db.record_visit("YouTube", "https://www.youtube.com")
                self.assertEqual(db.get_history()[0]["visit_count"], 2)
                db.clear_history()
                self.assertEqual(len(db.get_history()), 0)
            finally:
                db.close()


if __name__ == "__main__":
    unittest.main()
