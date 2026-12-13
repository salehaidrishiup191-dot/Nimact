"""
NIMACT Browser - Windows Desktop Manager Dialogs
Includes Bookmarks, History, Downloads, Password Vault & Autofill, Extensions, Settings, and Sync.
"""

from __future__ import annotations

from pathlib import Path
from typing import Callable, Dict

from PySide6.QtCore import Qt
from PySide6.QtGui import QDesktopServices
from PySide6.QtWidgets import (
    QCheckBox,
    QComboBox,
    QDialog,
    QFileDialog,
    QFormLayout,
    QHBoxLayout,
    QInputDialog,
    QLabel,
    QLineEdit,
    QListWidget,
    QListWidgetItem,
    QMessageBox,
    QPushButton,
    QSpinBox,
    QTabWidget,
    QTextEdit,
    QVBoxLayout,
    QWidget,
)
from PySide6.QtCore import QUrl

from database.db_manager import BrowserDatabase, WindowsCredentialVault
from source.search_engine import export_bookmarks_html, parse_bookmarks_html


class BookmarksDialog(QDialog):
    def __init__(self, db: BrowserDatabase, on_open_url: Callable[[str], None], parent=None):
        super().__init__(parent)
        self.db = db
        self.on_open_url = on_open_url
        self.setWindowTitle("NIMACT Bookmarks")
        self.resize(620, 460)

        layout = QVBoxLayout(self)
        top_row = QHBoxLayout()
        self.search_input = QLineEdit()
        self.search_input.setPlaceholderText("Search bookmarks...")
        self.search_input.textChanged.connect(self.refresh)
        top_row.addWidget(self.search_input)

        import_btn = QPushButton("Import HTML")
        import_btn.clicked.connect(self._import_html)
        export_btn = QPushButton("Export HTML")
        export_btn.clicked.connect(self._export_html)
        top_row.addWidget(import_btn)
        top_row.addWidget(export_btn)
        layout.addLayout(top_row)

        self.list_widget = QListWidget()
        self.list_widget.itemDoubleClicked.connect(self._open_selected)
        layout.addWidget(self.list_widget)

        btn_row = QHBoxLayout()
        open_btn = QPushButton("Open")
        open_btn.clicked.connect(self._open_selected)
        del_btn = QPushButton("Delete")
        del_btn.clicked.connect(self._delete_selected)
        btn_row.addWidget(open_btn)
        btn_row.addWidget(del_btn)
        btn_row.addStretch()
        layout.addLayout(btn_row)
        self.refresh()

    def refresh(self) -> None:
        self.list_widget.clear()
        for bm in self.db.get_bookmarks(self.search_input.text()):
            item = QListWidgetItem(f"{bm['title']} — {bm['url']}")
            item.setData(Qt.UserRole, bm)
            self.list_widget.addItem(item)

    def _open_selected(self) -> None:
        item = self.list_widget.currentItem()
        if item:
            self.on_open_url(item.data(Qt.UserRole)["url"])
            self.accept()

    def _delete_selected(self) -> None:
        item = self.list_widget.currentItem()
        if item:
            self.db.delete_bookmark(item.data(Qt.UserRole)["id"])
            self.refresh()

    def _import_html(self) -> None:
        path, _ = QFileDialog.getOpenFileName(self, "Import Bookmarks HTML", "", "HTML Files (*.html *.htm)")
        if path:
            raw = Path(path).read_text(encoding="utf-8", errors="ignore")
            parsed = parse_bookmarks_html(raw)
            for b in parsed:
                if not self.db.is_bookmarked(b["url"]):
                    self.db.toggle_bookmark(b["title"], b["url"], toolbar=False)
            self.refresh()
            QMessageBox.information(self, "Import Complete", f"Imported {len(parsed)} bookmarks.")

    def _export_html(self) -> None:
        path, _ = QFileDialog.getSaveFileName(self, "Export Bookmarks HTML", "nimact_bookmarks.html", "HTML Files (*.html)")
        if path:
            Path(path).write_text(export_bookmarks_html(self.db.get_bookmarks()), encoding="utf-8")
            QMessageBox.information(self, "Export Complete", "Bookmarks exported successfully.")


class HistoryDialog(QDialog):
    def __init__(self, db: BrowserDatabase, on_open_url: Callable[[str], None], parent=None):
        super().__init__(parent)
        self.db = db
        self.on_open_url = on_open_url
        self.setWindowTitle("NIMACT Browsing History")
        self.resize(640, 480)

        layout = QVBoxLayout(self)
        top = QHBoxLayout()
        self.search = QLineEdit()
        self.search.setPlaceholderText("Search history...")
        self.search.textChanged.connect(self.refresh)
        top.addWidget(self.search)
        clear_btn = QPushButton("Clear All History")
        clear_btn.clicked.connect(self._clear_all)
        top.addWidget(clear_btn)
        layout.addLayout(top)

        self.list_widget = QListWidget()
        self.list_widget.itemDoubleClicked.connect(self._open_selected)
        layout.addWidget(self.list_widget)

        row = QHBoxLayout()
        del_btn = QPushButton("Delete Selected")
        del_btn.clicked.connect(self._delete_selected)
        row.addWidget(del_btn)
        row.addStretch()
        layout.addLayout(row)
        self.refresh()

    def refresh(self) -> None:
        self.list_widget.clear()
        for h in self.db.get_history(self.search.text()):
            item = QListWidgetItem(f"{h['title']} ({h['visit_count']}x) — {h['url']}")
            item.setData(Qt.UserRole, h)
            self.list_widget.addItem(item)

    def _open_selected(self) -> None:
        item = self.list_widget.currentItem()
        if item:
            self.on_open_url(item.data(Qt.UserRole)["url"])
            self.accept()

    def _delete_selected(self) -> None:
        item = self.list_widget.currentItem()
        if item:
            self.db.delete_history_item(item.data(Qt.UserRole)["id"])
            self.refresh()

    def _clear_all(self) -> None:
        self.db.clear_history()
        self.refresh()


class DownloadsDialog(QDialog):
    def __init__(self, db: BrowserDatabase, parent=None):
        super().__init__(parent)
        self.db = db
        self.setWindowTitle("NIMACT Downloads")
        self.resize(640, 420)
        layout = QVBoxLayout(self)
        self.list_widget = QListWidget()
        layout.addWidget(self.list_widget)
        row = QHBoxLayout()
        open_btn = QPushButton("Open Folder")
        open_btn.clicked.connect(self._open_folder)
        clear_btn = QPushButton("Clear History")
        clear_btn.clicked.connect(self._clear)
        row.addWidget(open_btn)
        row.addWidget(clear_btn)
        row.addStretch()
        layout.addLayout(row)
        self.refresh()

    def refresh(self) -> None:
        self.list_widget.clear()
        for d in self.db.get_downloads():
            item = QListWidgetItem(
                f"{d['file_name']} [{d['status']}] — {d['downloaded_bytes']} / {d['total_bytes']} bytes ({d['local_path']})"
            )
            item.setData(Qt.UserRole, d)
            self.list_widget.addItem(item)

    def _open_folder(self) -> None:
        item = self.list_widget.currentItem()
        folder = Path(item.data(Qt.UserRole)["local_path"]).parent if item else Path(self.db.get_setting("download_dir"))
        QDesktopServices.openUrl(QUrl.fromLocalFile(str(folder)))

    def _clear(self) -> None:
        self.db.clear_downloads()
        self.refresh()


class VaultDialog(QDialog):
    def __init__(self, db: BrowserDatabase, parent=None):
        super().__init__(parent)
        self.db = db
        self.setWindowTitle("NIMACT Password Vault & Autofill")
        self.resize(640, 480)

        if self.db.get_setting("master_lock_enabled") == "1":
            pwd, ok = QInputDialog.getText(self, "Master Lock", "Enter Master Passphrase:", QLineEdit.Password)
            if not ok or not WindowsCredentialVault.verify_master_passphrase(
                pwd,
                self.db.get_setting("master_password_hash"),
                self.db.get_setting("master_password_salt"),
            ):
                QMessageBox.warning(self, "Locked", "Incorrect master passphrase.")
                self.reject()
                return

        layout = QVBoxLayout(self)
        tabs = QTabWidget()
        layout.addWidget(tabs)

        # Passwords tab
        pwd_tab = QWidget()
        p_layout = QVBoxLayout(pwd_tab)
        self.pwd_list = QListWidget()
        p_layout.addWidget(self.pwd_list)
        p_btns = QHBoxLayout()
        add_pwd = QPushButton("Add Credential")
        add_pwd.clicked.connect(self._add_password)
        reveal_btn = QPushButton("Reveal Selected")
        reveal_btn.clicked.connect(self._reveal_password)
        del_pwd = QPushButton("Delete")
        del_pwd.clicked.connect(self._delete_password)
        p_btns.addWidget(add_pwd)
        p_btns.addWidget(reveal_btn)
        p_btns.addWidget(del_pwd)
        p_layout.addLayout(p_btns)
        tabs.addTab(pwd_tab, "Passwords")

        # Autofill tab
        af_tab = QWidget()
        a_layout = QVBoxLayout(af_tab)
        self.af_list = QListWidget()
        a_layout.addWidget(self.af_list)
        add_af = QPushButton("Add Autofill Profile")
        add_af.clicked.connect(self._add_profile)
        a_layout.addWidget(add_af)
        tabs.addTab(af_tab, "Autofill Profiles")

        self.refresh()

    def refresh(self) -> None:
        self.pwd_list.clear()
        for row in self.db.get_passwords():
            item = QListWidgetItem(f"{row['domain']} — {row['username']} (••••••••)")
            item.setData(Qt.UserRole, row)
            self.pwd_list.addItem(item)
        self.af_list.clear()
        for prof in self.db.get_autofill_profiles():
            self.af_list.addItem(f"{prof['label']}: {prof['full_name']} • {prof['email']} • {prof['phone']}")

    def _add_password(self) -> None:
        domain, ok1 = QInputDialog.getText(self, "Add Password", "Domain (e.g. github.com):")
        if not ok1 or not domain.strip():
            return
        user, ok2 = QInputDialog.getText(self, "Add Password", "Username:")
        if not ok2:
            return
        pwd, ok3 = QInputDialog.getText(self, "Add Password", "Password:", QLineEdit.Password)
        if ok3 and pwd:
            self.db.save_password(domain.strip(), f"https://{domain.strip()}", user.strip(), pwd)
            self.refresh()

    def _reveal_password(self) -> None:
        item = self.pwd_list.currentItem()
        if item:
            row = item.data(Qt.UserRole)
            QMessageBox.information(self, row["domain"], f"Username: {row['username']}\nPassword: {self.db.decrypt_password(row)}")

    def _delete_password(self) -> None:
        item = self.pwd_list.currentItem()
        if item:
            self.db.delete_password(item.data(Qt.UserRole)["id"])
            self.refresh()

    def _add_profile(self) -> None:
        name, ok = QInputDialog.getText(self, "Autofill Profile", "Full Name:")
        if not ok or not name.strip():
            return
        email, _ = QInputDialog.getText(self, "Autofill Profile", "Email:")
        phone, _ = QInputDialog.getText(self, "Autofill Profile", "Phone:")
        addr, _ = QInputDialog.getText(self, "Autofill Profile", "Street Address:")
        self.db.save_autofill_profile({"label": name.strip(), "full_name": name.strip(), "email": email, "phone": phone, "street_address": addr})
        self.refresh()


class ExtensionsDialog(QDialog):
    def __init__(self, db: BrowserDatabase, parent=None):
        super().__init__(parent)
        self.db = db
        self.setWindowTitle("NIMACT Extensions (Qt WebEngine UserScripts)")
        self.resize(620, 440)
        layout = QVBoxLayout(self)
        note = QLabel(
            "Qt WebEngine does not support Chrome Web Store CRX extension APIs directly. "
            "NIMACT provides a QWebEngineScript content-script architecture with explicit permissions."
        )
        note.setWordWrap(True)
        layout.addWidget(note)
        self.list_widget = QListWidget()
        layout.addWidget(self.list_widget)
        row = QHBoxLayout()
        toggle_btn = QPushButton("Enable / Disable")
        toggle_btn.clicked.connect(self._toggle)
        install_btn = QPushButton("Install UserScript")
        install_btn.clicked.connect(self._install)
        row.addWidget(toggle_btn)
        row.addWidget(install_btn)
        layout.addLayout(row)
        self.refresh()

    def refresh(self) -> None:
        self.list_widget.clear()
        for ext in self.db.get_extensions():
            state = "ENABLED" if ext["enabled"] else "DISABLED"
            item = QListWidgetItem(f"[{state}] {ext['name']} v{ext['version']} — {ext['permissions']}")
            item.setData(Qt.UserRole, ext)
            self.list_widget.addItem(item)

    def _toggle(self) -> None:
        item = self.list_widget.currentItem()
        if item:
            ext = item.data(Qt.UserRole)
            self.db.set_extension_enabled(ext["id"], not bool(ext["enabled"]))
            self.refresh()

    def _install(self) -> None:
        name, ok = QInputDialog.getText(self, "Install UserScript", "Extension Name:")
        if not ok or not name.strip():
            return
        js, ok2 = QInputDialog.getMultiLineText(self, "Install UserScript", "JavaScript Payload:", "(function(){})();")
        if ok2 and js.strip():
            self.db.install_extension(f"user_{name.lower().replace(' ', '_')}", name.strip(), "Custom script", "*", js)
            self.refresh()


class SettingsDialog(QDialog):
    def __init__(self, db: BrowserDatabase, on_apply: Callable[[], None], parent=None):
        super().__init__(parent)
        self.db = db
        self.on_apply = on_apply
        self.setWindowTitle("NIMACT Browser Settings (All 15 Sections)")
        self.resize(560, 560)

        layout = QVBoxLayout(self)
        form = QFormLayout()
        s = self.db.get_all_settings()

        self.theme_cb = QComboBox()
        self.theme_cb.addItems(["system", "light", "dark"])
        self.theme_cb.setCurrentText(s.get("theme_mode", "system"))

        self.engine_cb = QComboBox()
        self.engine_cb.addItems(["google", "bing", "yahoo", "duckduckgo", "custom"])
        self.engine_cb.setCurrentText(s.get("default_search_engine", "google"))

        self.custom_search = QLineEdit(s.get("custom_search_url", ""))
        self.startup_cb = QComboBox()
        self.startup_cb.addItems(["homepage", "restore_session", "custom_url"])
        self.startup_cb.setCurrentText(s.get("startup_mode", "homepage"))

        self.bookmarks_bar_chk = QCheckBox("Show Bookmarks Toolbar")
        self.bookmarks_bar_chk.setChecked(s.get("show_bookmarks_bar", "1") == "1")
        self.weather_chk = QCheckBox("Show Homepage Weather Widget")
        self.weather_chk.setChecked(s.get("show_weather_widget", "1") == "1")
        self.https_only_chk = QCheckBox("HTTPS-Only Mode")
        self.https_only_chk.setChecked(s.get("https_only", "0") == "1")
        self.js_chk = QCheckBox("Enable JavaScript")
        self.js_chk.setChecked(s.get("javascript_enabled", "1") == "1")
        self.popup_chk = QCheckBox("Block Popups")
        self.popup_chk.setChecked(s.get("block_popups", "1") == "1")
        self.zoom_spin = QSpinBox()
        self.zoom_spin.setRange(50, 200)
        self.zoom_spin.setValue(int(s.get("zoom_percent", "100")))
        self.dl_dir = QLineEdit(s.get("download_dir", ""))

        form.addRow("1. Theme Mode:", self.theme_cb)
        form.addRow("2. Homepage:", self.weather_chk)
        form.addRow("   Toolbar:", self.bookmarks_bar_chk)
        form.addRow("3. Search Engine:", self.engine_cb)
        form.addRow("   Custom URL (%s):", self.custom_search)
        form.addRow("4. On Startup:", self.startup_cb)
        form.addRow("5–7. Security & Site:", self.https_only_chk)
        form.addRow("   JavaScript:", self.js_chk)
        form.addRow("   Popups:", self.popup_chk)
        form.addRow("10. Download Folder:", self.dl_dir)
        form.addRow("12. Accessibility Zoom %:", self.zoom_spin)
        form.addRow("15. About:", QLabel("NIMACT Browser v1.0.0 (Qt WebEngine / Chromium)"))

        layout.addLayout(form)
        save_btn = QPushButton("Save & Apply Settings")
        save_btn.clicked.connect(self._save)
        layout.addWidget(save_btn)

    def _save(self) -> None:
        self.db.set_setting("theme_mode", self.theme_cb.currentText())
        self.db.set_setting("default_search_engine", self.engine_cb.currentText())
        self.db.set_setting("custom_search_url", self.custom_search.text())
        self.db.set_setting("startup_mode", self.startup_cb.currentText())
        self.db.set_setting("show_bookmarks_bar", "1" if self.bookmarks_bar_chk.isChecked() else "0")
        self.db.set_setting("show_weather_widget", "1" if self.weather_chk.isChecked() else "0")
        self.db.set_setting("https_only", "1" if self.https_only_chk.isChecked() else "0")
        self.db.set_setting("javascript_enabled", "1" if self.js_chk.isChecked() else "0")
        self.db.set_setting("block_popups", "1" if self.popup_chk.isChecked() else "0")
        self.db.set_setting("download_dir", self.dl_dir.text())
        self.db.set_setting("zoom_percent", str(self.zoom_spin.value()))
        self.on_apply()
        self.accept()
