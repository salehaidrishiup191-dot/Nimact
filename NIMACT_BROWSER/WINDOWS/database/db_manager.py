"""
NIMACT Browser - Windows SQLite & Encrypted Vault Database Layer
Uses SQLite with indexed tables and Windows DPAPI / AES-256-GCM secret protection.
"""

from __future__ import annotations

import base64
import ctypes
import ctypes.wintypes
import hashlib
import hmac
import os
import sqlite3
import sys
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

from cryptography.hazmat.primitives.ciphers.aead import AESGCM


class WindowsCredentialVault:
    """Protects sensitive passwords and payment card numbers using Windows DPAPI + AES-256-GCM."""

    def __init__(self, key_file: Path):
        self.key_file = key_file
        self._key = self._load_or_create_key()

    def _dpapi_protect(self, data: bytes) -> bytes:
        if sys.platform != "win32":
            return data
        class DATA_BLOB(ctypes.Structure):
            _fields_ = [("cbData", ctypes.wintypes.DWORD), ("pbData", ctypes.POINTER(ctypes.c_char))]

        crypt32 = ctypes.windll.crypt32
        kernel32 = ctypes.windll.kernel32
        blob_in = DATA_BLOB(len(data), ctypes.cast(ctypes.create_string_buffer(data), ctypes.POINTER(ctypes.c_char)))
        blob_out = DATA_BLOB()
        if not crypt32.CryptProtectData(ctypes.byref(blob_in), "NIMACT_VAULT", None, None, None, 0, ctypes.byref(blob_out)):
            return data
        try:
            return ctypes.string_at(blob_out.pbData, blob_out.cbData)
        finally:
            kernel32.LocalFree(blob_out.pbData)

    def _dpapi_unprotect(self, data: bytes) -> bytes:
        if sys.platform != "win32":
            return data
        class DATA_BLOB(ctypes.Structure):
            _fields_ = [("cbData", ctypes.wintypes.DWORD), ("pbData", ctypes.POINTER(ctypes.c_char))]

        crypt32 = ctypes.windll.crypt32
        kernel32 = ctypes.windll.kernel32
        blob_in = DATA_BLOB(len(data), ctypes.cast(ctypes.create_string_buffer(data), ctypes.POINTER(ctypes.c_char)))
        blob_out = DATA_BLOB()
        if not crypt32.CryptUnprotectData(ctypes.byref(blob_in), None, None, None, None, 0, ctypes.byref(blob_out)):
            return data
        try:
            return ctypes.string_at(blob_out.pbData, blob_out.cbData)
        finally:
            kernel32.LocalFree(blob_out.pbData)

    def _load_or_create_key(self) -> bytes:
        self.key_file.parent.mkdir(parents=True, exist_ok=True)
        if self.key_file.exists():
            raw = self.key_file.read_bytes()
            unprotected = self._dpapi_unprotect(raw)
            if len(unprotected) == 32:
                return unprotected
        key = AESGCM.generate_key(bit_length=256)
        self.key_file.write_bytes(self._dpapi_protect(key))
        try:
            os.chmod(self.key_file, 0o600)
        except OSError:
            pass
        return key

    def encrypt(self, plaintext: str) -> Tuple[str, str]:
        if not plaintext:
            return "", ""
        nonce = os.urandom(12)
        aesgcm = AESGCM(self._key)
        ct = aesgcm.encrypt(nonce, plaintext.encode("utf-8"), None)
        return base64.b64encode(ct).decode("ascii"), base64.b64encode(nonce).decode("ascii")

    def decrypt(self, ciphertext_b64: str, iv_b64: str) -> str:
        if not ciphertext_b64 or not iv_b64:
            return ""
        try:
            ct = base64.b64decode(ciphertext_b64)
            nonce = base64.b64decode(iv_b64)
            aesgcm = AESGCM(self._key)
            return aesgcm.decrypt(nonce, ct, None).decode("utf-8")
        except Exception:
            return ""

    @staticmethod
    def hash_master_passphrase(passphrase: str, salt_b64: Optional[str] = None) -> Tuple[str, str]:
        salt = base64.b64decode(salt_b64) if salt_b64 else os.urandom(16)
        digest = hashlib.pbkdf2_hmac("sha256", passphrase.encode("utf-8"), salt, 120_000)
        return base64.b64encode(digest).decode("ascii"), base64.b64encode(salt).decode("ascii")

    @staticmethod
    def verify_master_passphrase(passphrase: str, expected_hash_b64: str, salt_b64: str) -> bool:
        if not expected_hash_b64 or not salt_b64:
            return False
        actual, _ = WindowsCredentialVault.hash_master_passphrase(passphrase, salt_b64)
        return hmac.compare_digest(actual, expected_hash_b64)


class BrowserDatabase:
    def __init__(self, data_dir: Optional[Path] = None):
        if data_dir is None:
            base = Path(os.environ.get("LOCALAPPDATA", Path.home() / ".local" / "share"))
            data_dir = base / "NIMACT" / "Browser"
        self.data_dir = Path(data_dir)
        self.data_dir.mkdir(parents=True, exist_ok=True)
        self.db_path = self.data_dir / "nimact_browser.sqlite3"
        self.vault = WindowsCredentialVault(self.data_dir / "vault.key")
        self.conn = sqlite3.connect(str(self.db_path), check_same_thread=False)
        self.conn.row_factory = sqlite3.Row
        self._init_schema()
        self._seed_defaults()

    def _init_schema(self) -> None:
        cur = self.conn.cursor()
        cur.executescript(
            """
            CREATE TABLE IF NOT EXISTS bookmark_folders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                parent_id INTEGER,
                created_at INTEGER NOT NULL
            );
            CREATE TABLE IF NOT EXISTS bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                folder_id INTEGER,
                show_on_toolbar INTEGER DEFAULT 0,
                position INTEGER DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            );
            CREATE INDEX IF NOT EXISTS idx_bookmarks_url ON bookmarks(url);

            CREATE TABLE IF NOT EXISTS browsing_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                visit_count INTEGER DEFAULT 1,
                last_visited_at INTEGER NOT NULL
            );
            CREATE INDEX IF NOT EXISTS idx_history_visited ON browsing_history(last_visited_at DESC);
            CREATE INDEX IF NOT EXISTS idx_history_url ON browsing_history(url);

            CREATE TABLE IF NOT EXISTS download_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                file_name TEXT NOT NULL,
                url TEXT NOT NULL,
                local_path TEXT NOT NULL,
                mime_type TEXT DEFAULT 'application/octet-stream',
                total_bytes INTEGER DEFAULT -1,
                downloaded_bytes INTEGER DEFAULT 0,
                status TEXT DEFAULT 'PENDING',
                created_at INTEGER NOT NULL
            );

            CREATE TABLE IF NOT EXISTS browser_settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            );

            CREATE TABLE IF NOT EXISTS tab_groups (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                color_hex TEXT NOT NULL
            );

            CREATE TABLE IF NOT EXISTS saved_sessions (
                tab_id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                group_id TEXT,
                is_pinned INTEGER DEFAULT 0,
                is_muted INTEGER DEFAULT 0,
                position INTEGER DEFAULT 0,
                is_active INTEGER DEFAULT 0
            );

            CREATE TABLE IF NOT EXISTS recently_closed_tabs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                closed_at INTEGER NOT NULL
            );

            CREATE TABLE IF NOT EXISTS password_credentials (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                domain TEXT NOT NULL,
                origin_url TEXT NOT NULL,
                username TEXT NOT NULL,
                encrypted_password TEXT NOT NULL,
                iv TEXT NOT NULL,
                created_at INTEGER NOT NULL
            );
            CREATE INDEX IF NOT EXISTS idx_pwd_domain ON password_credentials(domain);

            CREATE TABLE IF NOT EXISTS autofill_profiles (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                label TEXT NOT NULL,
                full_name TEXT,
                email TEXT,
                phone TEXT,
                street_address TEXT,
                city TEXT,
                postal_code TEXT,
                country TEXT,
                encrypted_card TEXT,
                card_iv TEXT,
                card_last4 TEXT,
                card_expiry TEXT
            );

            CREATE TABLE IF NOT EXISTS homepage_shortcuts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                accent_hex TEXT DEFAULT '#2451E8',
                position INTEGER DEFAULT 0
            );

            CREATE TABLE IF NOT EXISTS browser_extensions (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                version TEXT NOT NULL,
                description TEXT NOT NULL,
                permissions TEXT NOT NULL,
                match_pattern TEXT NOT NULL,
                js_payload TEXT NOT NULL,
                enabled INTEGER DEFAULT 1,
                is_builtin INTEGER DEFAULT 0
            );
            """
        )
        self.conn.commit()

    def _seed_defaults(self) -> None:
        defaults = {
            "theme_mode": "system",
            "default_search_engine": "google",
            "custom_search_url": "",
            "startup_mode": "homepage",
            "startup_custom_url": "https://www.google.com",
            "show_bookmarks_bar": "1",
            "show_weather_widget": "1",
            "show_news_shortcuts": "1",
            "block_third_party_cookies": "1",
            "do_not_track": "1",
            "block_popups": "1",
            "https_only": "0",
            "javascript_enabled": "1",
            "offer_save_passwords": "1",
            "master_lock_enabled": "0",
            "master_password_hash": "",
            "master_password_salt": "",
            "download_dir": str(Path.home() / "Downloads" / "NIMACT"),
            "zoom_percent": "100",
            "sync_enabled": "0",
            "sync_server_url": "",
            "sync_account_email": "",
        }
        cur = self.conn.cursor()
        for k, v in defaults.items():
            cur.execute("INSERT OR IGNORE INTO browser_settings (key, value) VALUES (?, ?)", (k, v))

        if cur.execute("SELECT COUNT(*) FROM homepage_shortcuts").fetchone()[0] == 0:
            shortcuts = [
                ("Google", "https://www.google.com", "#2451E8", 0),
                ("YouTube", "https://www.youtube.com", "#E11D48", 1),
                ("Wikipedia", "https://www.wikipedia.org", "#475569", 2),
                ("GitHub", "https://github.com", "#1E293B", 3),
                ("Amazon", "https://www.amazon.com", "#D97706", 4),
                ("ChatGPT", "https://chatgpt.com", "#059669", 5),
            ]
            cur.executemany(
                "INSERT INTO homepage_shortcuts (title, url, accent_hex, position) VALUES (?, ?, ?, ?)",
                shortcuts,
            )

        if cur.execute("SELECT COUNT(*) FROM browser_extensions").fetchone()[0] == 0:
            cur.execute(
                """
                INSERT INTO browser_extensions (id, name, version, description, permissions, match_pattern, js_payload, enabled, is_builtin)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    "nimact_tracker_shield",
                    "NIMACT Script Tracker Guard",
                    "1.0.0",
                    "Disables navigator.sendBeacon tracking pings inside Qt WebEngine tabs.",
                    "Intercept navigator.sendBeacon",
                    "*",
                    "if(navigator&&navigator.sendBeacon){navigator.sendBeacon=function(){return false;};}",
                    1,
                    1,
                ),
            )
        self.conn.commit()

    def get_setting(self, key: str, default: str = "") -> str:
        row = self.conn.execute("SELECT value FROM browser_settings WHERE key = ?", (key,)).fetchone()
        return row["value"] if row else default

    def set_setting(self, key: str, value: str) -> None:
        self.conn.execute(
            "INSERT OR REPLACE INTO browser_settings (key, value) VALUES (?, ?)",
            (key, str(value)),
        )
        self.conn.commit()

    def get_all_settings(self) -> Dict[str, str]:
        rows = self.conn.execute("SELECT key, value FROM browser_settings").fetchall()
        return {r["key"]: r["value"] for r in rows}

    def record_visit(self, title: str, url: str) -> None:
        if not url or url.startswith("nimact://"):
            return
        now = int(time.time() * 1000)
        row = self.conn.execute("SELECT id, visit_count FROM browsing_history WHERE url = ?", (url,)).fetchone()
        if row:
            self.conn.execute(
                "UPDATE browsing_history SET title = ?, visit_count = ?, last_visited_at = ? WHERE id = ?",
                (title or url, row["visit_count"] + 1, now, row["id"]),
            )
        else:
            self.conn.execute(
                "INSERT INTO browsing_history (title, url, visit_count, last_visited_at) VALUES (?, ?, 1, ?)",
                (title or url, url, now),
            )
        self.conn.commit()

    def get_history(self, query: str = "") -> List[Dict[str, Any]]:
        if query.strip():
            like = f"%{query.strip()}%"
            rows = self.conn.execute(
                "SELECT * FROM browsing_history WHERE title LIKE ? OR url LIKE ? ORDER BY last_visited_at DESC LIMIT 300",
                (like, like),
            ).fetchall()
        else:
            rows = self.conn.execute(
                "SELECT * FROM browsing_history ORDER BY last_visited_at DESC LIMIT 300"
            ).fetchall()
        return [dict(r) for r in rows]

    def get_frequent_sites(self, limit: int = 6) -> List[Dict[str, Any]]:
        rows = self.conn.execute(
            "SELECT * FROM browsing_history ORDER BY visit_count DESC, last_visited_at DESC LIMIT ?",
            (limit,),
        ).fetchall()
        return [dict(r) for r in rows]

    def delete_history_item(self, item_id: int) -> None:
        self.conn.execute("DELETE FROM browsing_history WHERE id = ?", (item_id,))
        self.conn.commit()

    def clear_history(self) -> None:
        self.conn.execute("DELETE FROM browsing_history")
        self.conn.commit()

    def toggle_bookmark(self, title: str, url: str, toolbar: bool = True) -> bool:
        existing = self.conn.execute("SELECT id FROM bookmarks WHERE url = ?", (url,)).fetchone()
        now = int(time.time() * 1000)
        if existing:
            self.conn.execute("DELETE FROM bookmarks WHERE id = ?", (existing["id"],))
            self.conn.commit()
            return False
        self.conn.execute(
            "INSERT INTO bookmarks (title, url, show_on_toolbar, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
            (title or url, url, 1 if toolbar else 0, now, now),
        )
        self.conn.commit()
        return True

    def is_bookmarked(self, url: str) -> bool:
        return self.conn.execute("SELECT 1 FROM bookmarks WHERE url = ?", (url,)).fetchone() is not None

    def get_bookmarks(self, query: str = "") -> List[Dict[str, Any]]:
        if query.strip():
            like = f"%{query.strip()}%"
            rows = self.conn.execute(
                "SELECT * FROM bookmarks WHERE title LIKE ? OR url LIKE ? ORDER BY position ASC, created_at DESC",
                (like, like),
            ).fetchall()
        else:
            rows = self.conn.execute("SELECT * FROM bookmarks ORDER BY position ASC, created_at DESC").fetchall()
        return [dict(r) for r in rows]

    def delete_bookmark(self, bm_id: int) -> None:
        self.conn.execute("DELETE FROM bookmarks WHERE id = ?", (bm_id,))
        self.conn.commit()

    def save_password(self, domain: str, origin_url: str, username: str, raw_password: str) -> None:
        ct, iv = self.vault.encrypt(raw_password)
        now = int(time.time() * 1000)
        self.conn.execute(
            """
            INSERT INTO password_credentials (domain, origin_url, username, encrypted_password, iv, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            (domain.lower(), origin_url, username, ct, iv, now),
        )
        self.conn.commit()

    def get_passwords(self) -> List[Dict[str, Any]]:
        rows = self.conn.execute("SELECT * FROM password_credentials ORDER BY domain ASC").fetchall()
        return [dict(r) for r in rows]

    def decrypt_password(self, row: Dict[str, Any]) -> str:
        return self.vault.decrypt(row["encrypted_password"], row["iv"])

    def delete_password(self, pwd_id: int) -> None:
        self.conn.execute("DELETE FROM password_credentials WHERE id = ?", (pwd_id,))
        self.conn.commit()

    def save_autofill_profile(self, profile: Dict[str, str]) -> None:
        card_num = "".join(c for c in profile.get("card_number", "") if c.isdigit())
        enc_card, card_iv = self.vault.encrypt(card_num) if card_num else ("", "")
        self.conn.execute(
            """
            INSERT INTO autofill_profiles
            (label, full_name, email, phone, street_address, city, postal_code, country, encrypted_card, card_iv, card_last4, card_expiry)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                profile.get("label", "Personal"),
                profile.get("full_name", ""),
                profile.get("email", ""),
                profile.get("phone", ""),
                profile.get("street_address", ""),
                profile.get("city", ""),
                profile.get("postal_code", ""),
                profile.get("country", ""),
                enc_card,
                card_iv,
                card_num[-4:] if len(card_num) >= 4 else "",
                profile.get("card_expiry", ""),
            ),
        )
        self.conn.commit()

    def get_autofill_profiles(self) -> List[Dict[str, Any]]:
        rows = self.conn.execute("SELECT * FROM autofill_profiles ORDER BY id DESC").fetchall()
        return [dict(r) for r in rows]

    def get_shortcuts(self) -> List[Dict[str, Any]]:
        rows = self.conn.execute("SELECT * FROM homepage_shortcuts ORDER BY position ASC").fetchall()
        return [dict(r) for r in rows]

    def add_shortcut(self, title: str, url: str) -> None:
        pos = self.conn.execute("SELECT COUNT(*) FROM homepage_shortcuts").fetchone()[0]
        self.conn.execute(
            "INSERT INTO homepage_shortcuts (title, url, position) VALUES (?, ?, ?)",
            (title, url, pos),
        )
        self.conn.commit()

    def delete_shortcut(self, sc_id: int) -> None:
        self.conn.execute("DELETE FROM homepage_shortcuts WHERE id = ?", (sc_id,))
        self.conn.commit()

    def save_session_tabs(self, tabs: List[Dict[str, Any]]) -> None:
        self.conn.execute("DELETE FROM saved_sessions")
        for idx, t in enumerate(tabs):
            self.conn.execute(
                """
                INSERT INTO saved_sessions (tab_id, title, url, group_id, is_pinned, is_muted, position, is_active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    t["tab_id"],
                    t["title"],
                    t["url"],
                    t.get("group_id"),
                    1 if t.get("is_pinned") else 0,
                    1 if t.get("is_muted") else 0,
                    idx,
                    1 if t.get("is_active") else 0,
                ),
            )
        self.conn.commit()

    def get_saved_session_tabs(self) -> List[Dict[str, Any]]:
        rows = self.conn.execute("SELECT * FROM saved_sessions ORDER BY is_pinned DESC, position ASC").fetchall()
        return [dict(r) for r in rows]

    def push_recently_closed(self, title: str, url: str) -> None:
        if not url or url.startswith("nimact://"):
            return
        self.conn.execute(
            "INSERT INTO recently_closed_tabs (title, url, closed_at) VALUES (?, ?, ?)",
            (title or url, url, int(time.time() * 1000)),
        )
        self.conn.commit()

    def pop_recently_closed(self) -> Optional[Dict[str, Any]]:
        row = self.conn.execute("SELECT * FROM recently_closed_tabs ORDER BY closed_at DESC LIMIT 1").fetchone()
        if not row:
            return None
        self.conn.execute("DELETE FROM recently_closed_tabs WHERE id = ?", (row["id"],))
        self.conn.commit()
        return dict(row)

    def get_extensions(self) -> List[Dict[str, Any]]:
        rows = self.conn.execute("SELECT * FROM browser_extensions").fetchall()
        return [dict(r) for r in rows]

    def set_extension_enabled(self, ext_id: str, enabled: bool) -> None:
        self.conn.execute(
            "UPDATE browser_extensions SET enabled = ? WHERE id = ?",
            (1 if enabled else 0, ext_id),
        )
        self.conn.commit()

    def install_extension(self, ext_id: str, name: str, desc: str, pattern: str, js_payload: str) -> None:
        self.conn.execute(
            """
            INSERT OR REPLACE INTO browser_extensions
            (id, name, version, description, permissions, match_pattern, js_payload, enabled, is_builtin)
            VALUES (?, ?, '1.0.0', ?, ?, ?, ?, 1, 0)
            """,
            (ext_id, name, desc, f"Inject content script on {pattern}", pattern, js_payload),
        )
        self.conn.commit()

    def remove_extension(self, ext_id: str) -> None:
        self.conn.execute("DELETE FROM browser_extensions WHERE id = ? AND is_builtin = 0", (ext_id,))
        self.conn.commit()

    def record_download(self, file_name: str, url: str, local_path: str, status: str = "DOWNLOADING") -> int:
        cur = self.conn.execute(
            """
            INSERT INTO download_history (file_name, url, local_path, status, created_at)
            VALUES (?, ?, ?, ?, ?)
            """,
            (file_name, url, local_path, status, int(time.time() * 1000)),
        )
        self.conn.commit()
        return int(cur.lastrowid)

    def update_download(self, dl_id: int, downloaded: int, total: int, status: str) -> None:
        self.conn.execute(
            "UPDATE download_history SET downloaded_bytes = ?, total_bytes = ?, status = ? WHERE id = ?",
            (downloaded, total, status, dl_id),
        )
        self.conn.commit()

    def get_downloads(self) -> List[Dict[str, Any]]:
        rows = self.conn.execute("SELECT * FROM download_history ORDER BY created_at DESC").fetchall()
        return [dict(r) for r in rows]

    def clear_downloads(self) -> None:
        self.conn.execute("DELETE FROM download_history")
        self.conn.commit()

    def close(self) -> None:
        self.conn.close()
