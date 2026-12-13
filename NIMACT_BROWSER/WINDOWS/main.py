"""
NIMACT Browser - Windows Desktop Application (PySide6 + Qt WebEngine Chromium)
Version: 1.0.0 | Developer: NIMACT
"""

from __future__ import annotations

import os
import sys
import uuid
from pathlib import Path
from typing import List, Optional

# Ensure local packages resolve cleanly whether run from WINDOWS/ or PyInstaller bundle
ROOT_DIR = Path(__file__).resolve().parent
if str(ROOT_DIR) not in sys.path:
    sys.path.insert(0, str(ROOT_DIR))

from PySide6.QtCore import QPoint, QSize, Qt, QUrl
from PySide6.QtGui import QAction, QIcon, QKeySequence, QShortcut
from PySide6.QtWebEngineCore import (
    QWebEngineDownloadRequest,
    QWebEnginePage,
    QWebEngineProfile,
    QWebEngineScript,
    QWebEngineSettings,
)
from PySide6.QtWebEngineWidgets import QWebEngineView
from PySide6.QtWidgets import (
    QApplication,
    QDockWidget,
    QFileDialog,
    QHBoxLayout,
    QLineEdit,
    QMainWindow,
    QMenu,
    QMessageBox,
    QProgressBar,
    QPushButton,
    QSystemTrayIcon,
    QTabWidget,
    QToolBar,
    QVBoxLayout,
    QWidget,
)

from database.db_manager import BrowserDatabase
from source.browser_dialogs import (
    BookmarksDialog,
    DownloadsDialog,
    ExtensionsDialog,
    HistoryDialog,
    SettingsDialog,
    VaultDialog,
)
from source.nimact_homepage import render_homepage_html
from source.search_engine import fetch_weather_snapshot, resolve_omnibox_input


class NimactWebPage(QWebEnginePage):
    def __init__(self, profile: QWebEngineProfile, on_new_tab_cb, parent=None):
        super().__init__(profile, parent)
        self._on_new_tab_cb = on_new_tab_cb

    def acceptNavigationRequest(self, url: QUrl, nav_type, is_main_frame: bool) -> bool:
        if url.scheme() == "nimact" and url.host() == "navigate":
            query = url.query()
            if query.startswith("q="):
                raw = QUrl.fromPercentEncoding(query[2:].encode("utf-8"))
                self._on_new_tab_cb(raw, navigate_current=True)
                return False
        return super().acceptNavigationRequest(url, nav_type, is_main_frame)

    def createWindow(self, win_type):
        return self._on_new_tab_cb("", navigate_current=False).page()


class NimactBrowserWindow(QMainWindow):
    OPEN_WINDOWS: List["NimactBrowserWindow"] = []

    def __init__(self, db: BrowserDatabase, private_mode: bool = False):
        super().__init__()
        self.db = db
        self.private_mode = private_mode
        self.weather_cache = fetch_weather_snapshot()
        NimactBrowserWindow.OPEN_WINDOWS.append(self)

        title_suffix = " (Private Mode)" if private_mode else ""
        self.setWindowTitle(f"NIMACT Browser{title_suffix}")
        self.resize(1280, 820)

        if private_mode:
            self.profile = QWebEngineProfile(self)  # Off-the-record ephemeral profile
        else:
            self.profile = QWebEngineProfile.defaultProfile()
        self.profile.downloadRequested.connect(self._handle_download)

        self._apply_profile_settings()

        # Central Layout
        central = QWidget()
        self.setCentralWidget(central)
        main_layout = QVBoxLayout(central)
        main_layout.setContentsMargins(0, 0, 0, 0)
        main_layout.setSpacing(0)

        self._build_toolbar()
        self.bookmarks_bar = QToolBar("Bookmarks")
        self.addToolBar(Qt.TopToolBarArea, self.bookmarks_bar)
        self.addToolBarBreak(Qt.TopToolBarArea)
        self._refresh_bookmarks_bar()

        self.progress_bar = QProgressBar()
        self.progress_bar.setMaximumHeight(3)
        self.progress_bar.setTextVisible(False)
        self.progress_bar.hide()
        main_layout.addWidget(self.progress_bar)

        # Find in page bar
        self.find_bar = QWidget()
        find_layout = QHBoxLayout(self.find_bar)
        find_layout.setContentsMargins(8, 4, 8, 4)
        self.find_input = QLineEdit()
        self.find_input.setPlaceholderText("Find in page...")
        self.find_input.textChanged.connect(self._find_text)
        find_next = QPushButton("Next")
        find_next.clicked.connect(lambda: self._find_text(self.find_input.text()))
        find_close = QPushButton("Close")
        find_close.clicked.connect(self.find_bar.hide)
        find_layout.addWidget(self.find_input)
        find_layout.addWidget(find_next)
        find_layout.addWidget(find_close)
        self.find_bar.hide()
        main_layout.addWidget(self.find_bar)

        # Multi-tab container
        self.tabs = QTabWidget()
        self.tabs.setTabsClosable(True)
        self.tabs.setMovable(True)
        self.tabs.setDocumentMode(True)
        self.tabs.tabCloseRequested.connect(self.close_tab)
        self.tabs.currentChanged.connect(self._on_tab_changed)
        self.tabs.tabBar().setContextMenuPolicy(Qt.CustomContextMenu)
        self.tabs.tabBar().customContextMenuRequested.connect(self._tab_context_menu)
        main_layout.addWidget(self.tabs)

        self._register_shortcuts()
        self._setup_tray()
        self._restore_or_open_startup()

    def _apply_profile_settings(self) -> None:
        s = self.profile.settings()
        s.setAttribute(QWebEngineSettings.PluginsEnabled, True)
        s.setAttribute(QWebEngineSettings.PdfViewerEnabled, True)
        s.setAttribute(QWebEngineSettings.FullScreenSupportEnabled, True)
        s.setAttribute(QWebEngineSettings.JavascriptEnabled, self.db.get_setting("javascript_enabled", "1") == "1")
        s.setAttribute(QWebEngineSettings.JavascriptCanOpenWindows, self.db.get_setting("block_popups", "1") != "1")

        # Inject enabled QWebEngineScript extensions
        self.profile.scripts().clear()
        for ext in self.db.get_extensions():
            if ext["enabled"]:
                script = QWebEngineScript()
                script.setName(ext["id"])
                script.setSourceCode(ext["js_payload"])
                script.setInjectionPoint(QWebEngineScript.DocumentReady)
                script.setWorldId(QWebEngineScript.MainWorld)
                self.profile.scripts().insert(script)

    def _build_toolbar(self) -> None:
        nav = QToolBar("Navigation")
        nav.setIconSize(QSize(20, 20))
        self.addToolBar(nav)

        self.back_act = QAction("◀", self)
        self.back_act.triggered.connect(lambda: self._current_view() and self._current_view().back())
        nav.addAction(self.back_act)

        self.fwd_act = QAction("▶", self)
        self.fwd_act.triggered.connect(lambda: self._current_view() and self._current_view().forward())
        nav.addAction(self.fwd_act)

        self.reload_act = QAction("⟳", self)
        self.reload_act.triggered.connect(lambda: self._current_view() and self._current_view().reload())
        nav.addAction(self.reload_act)

        home_act = QAction("⌂", self)
        home_act.triggered.connect(self._go_home)
        nav.addAction(home_act)

        self.sec_label = QPushButton("🔒")
        self.sec_label.setFlat(True)
        self.sec_label.clicked.connect(self._show_security_info)
        nav.addWidget(self.sec_label)

        self.url_bar = QLineEdit()
        self.url_bar.setPlaceholderText("Search or enter website URL...")
        self.url_bar.returnPressed.connect(lambda: self.navigate_current(self.url_bar.text()))
        nav.addWidget(self.url_bar)

        self.star_act = QAction("☆", self)
        self.star_act.triggered.connect(self._toggle_bookmark)
        nav.addAction(self.star_act)

        new_tab_act = QAction("+", self)
        new_tab_act.triggered.connect(lambda: self.add_tab("nimact://home"))
        nav.addAction(new_tab_act)

        menu_btn = QPushButton("☰")
        menu = QMenu(self)
        menu.addAction("New Tab", lambda: self.add_tab("nimact://home"))
        menu.addAction("New Window", lambda: NimactBrowserWindow(self.db, False).show())
        menu.addAction("New Private Window", lambda: NimactBrowserWindow(self.db, True).show())
        menu.addAction("Reopen Closed Tab", self._reopen_closed_tab)
        menu.addSeparator()
        menu.addAction("Bookmarks", lambda: BookmarksDialog(self.db, self.navigate_current, self).exec())
        menu.addAction("History", lambda: HistoryDialog(self.db, self.navigate_current, self).exec())
        menu.addAction("Downloads", lambda: DownloadsDialog(self.db, self).exec())
        menu.addAction("Passwords & Autofill", lambda: VaultDialog(self.db, self).exec())
        menu.addAction("Extensions", lambda: ExtensionsDialog(self.db, self).exec())
        menu.addSeparator()
        menu.addAction("Find in Page", self._toggle_find_bar)
        menu.addAction("Save Page as PDF", self._save_pdf)
        menu.addAction("Developer Tools", self._open_devtools)
        menu.addAction("Settings", lambda: SettingsDialog(self.db, self._on_settings_applied, self).exec())
        menu_btn.setMenu(menu)
        nav.addWidget(menu_btn)

    def _register_shortcuts(self) -> None:
        QShortcut(QKeySequence("Ctrl+T"), self, lambda: self.add_tab("nimact://home"))
        QShortcut(QKeySequence("Ctrl+W"), self, lambda: self.close_tab(self.tabs.currentIndex()))
        QShortcut(QKeySequence("Ctrl+Shift+T"), self, self._reopen_closed_tab)
        QShortcut(QKeySequence("Ctrl+Shift+N"), self, lambda: NimactBrowserWindow(self.db, True).show())
        QShortcut(QKeySequence("Ctrl+L"), self, self.url_bar.setFocus)
        QShortcut(QKeySequence("Ctrl+F"), self, self._toggle_find_bar)
        QShortcut(QKeySequence("Ctrl+H"), self, lambda: HistoryDialog(self.db, self.navigate_current, self).exec())
        QShortcut(QKeySequence("Ctrl+J"), self, lambda: DownloadsDialog(self.db, self).exec())
        QShortcut(QKeySequence("Ctrl+D"), self, self._toggle_bookmark)
        QShortcut(QKeySequence("Ctrl+P"), self, self._save_pdf)
        QShortcut(QKeySequence("F12"), self, self._open_devtools)

    def _setup_tray(self) -> None:
        if QSystemTrayIcon.isSystemTrayAvailable():
            self.tray = QSystemTrayIcon(self)
            self.tray.setToolTip("NIMACT Browser")
            self.tray.show()

    def _restore_or_open_startup(self) -> None:
        if not self.private_mode and self.db.get_setting("startup_mode") == "restore_session":
            saved = self.db.get_saved_session_tabs()
            if saved:
                for row in saved:
                    self.add_tab(row["url"], pinned=bool(row["is_pinned"]))
                return
        self.add_tab("nimact://home")

    def add_tab(self, raw_url: str = "nimact://home", pinned: bool = False) -> QWebEngineView:
        view = QWebEngineView()
        view.setProperty("tab_id", str(uuid.uuid4()))
        view.setProperty("pinned", pinned)
        view.setProperty("current_nimact_url", raw_url)

        page = NimactWebPage(self.profile, self._handle_page_nav, view)
        view.setPage(page)

        view.urlChanged.connect(lambda u, v=view: self._on_url_changed(v, u))
        view.titleChanged.connect(lambda t, v=view: self._on_title_changed(v, t))
        view.loadProgress.connect(lambda p, v=view: self._on_load_progress(v, p))
        view.loadFinished.connect(lambda ok, v=view: self._on_load_finished(v, ok))

        idx = self.tabs.addTab(view, "New Tab")
        self.tabs.setCurrentIndex(idx)
        self._load_in_view(view, raw_url)
        return view

    def _handle_page_nav(self, raw: str, navigate_current: bool = True) -> QWebEngineView:
        if navigate_current and self._current_view():
            self.navigate_current(raw)
            return self._current_view()
        return self.add_tab(raw or "nimact://home")

    def _load_in_view(self, view: QWebEngineView, raw_input: str) -> None:
        resolved = resolve_omnibox_input(
            raw_input,
            self.db.get_setting("default_search_engine", "google"),
            self.db.get_setting("custom_search_url", ""),
        )
        view.setProperty("current_nimact_url", resolved)
        if resolved in ("nimact://home", "nimact://private"):
            html_str = render_homepage_html(
                shortcuts=self.db.get_shortcuts(),
                frequent_sites=self.db.get_frequent_sites(),
                weather=self.weather_cache if self.db.get_setting("show_weather_widget") == "1" else None,
                engine_name=self.db.get_setting("default_search_engine", "google").capitalize(),
                dark_mode=self.db.get_setting("theme_mode") == "dark",
                private_mode=self.private_mode or resolved == "nimact://private",
            )
            view.setHtml(html_str, QUrl("nimact://home"))
            self.url_bar.setText("")
        else:
            if self.db.get_setting("https_only") == "1" and resolved.startswith("http://"):
                resolved = "https://" + resolved[7:]
            view.setUrl(QUrl(resolved))

    def navigate_current(self, raw_input: str) -> None:
        v = self._current_view()
        if v:
            self._load_in_view(v, raw_input)

    def close_tab(self, index: int) -> None:
        if self.tabs.count() <= 1:
            self.add_tab("nimact://home")
        widget = self.tabs.widget(index)
        if isinstance(widget, QWebEngineView) and not self.private_mode:
            url = widget.property("current_nimact_url") or widget.url().toString()
            self.db.push_recently_closed(self.tabs.tabText(index), url)
        self.tabs.removeTab(index)
        if widget:
            widget.deleteLater()

    def _reopen_closed_tab(self) -> None:
        item = self.db.pop_recently_closed()
        if item:
            self.add_tab(item["url"])

    def _current_view(self) -> Optional[QWebEngineView]:
        w = self.tabs.currentWidget()
        return w if isinstance(w, QWebEngineView) else None

    def _on_tab_changed(self, index: int) -> None:
        v = self._current_view()
        if v:
            u = v.property("current_nimact_url") or v.url().toString()
            self.url_bar.setText("" if u.startswith("nimact://") else u)
            self._update_security_badge(u)
            self._update_star_icon(u)

    def _on_url_changed(self, view: QWebEngineView, qurl: QUrl) -> None:
        s = qurl.toString()
        if s.startswith("nimact://"):
            return
        view.setProperty("current_nimact_url", s)
        if view == self._current_view():
            self.url_bar.setText(s)
            self._update_security_badge(s)
            self._update_star_icon(s)

    def _on_title_changed(self, view: QWebEngineView, title: str) -> None:
        idx = self.tabs.indexOf(view)
        if idx >= 0:
            self.tabs.setTabText(idx, (title or "New Tab")[:24])

    def _on_load_progress(self, view: QWebEngineView, progress: int) -> None:
        if view == self._current_view():
            if progress < 100:
                self.progress_bar.show()
                self.progress_bar.setValue(progress)
            else:
                self.progress_bar.hide()

    def _on_load_finished(self, view: QWebEngineView, ok: bool) -> None:
        if view == self._current_view():
            self.progress_bar.hide()
        u = view.url().toString()
        if ok and not self.private_mode and not u.startswith("nimact://") and u != "about:blank":
            self.db.record_visit(view.title(), u)
        self._save_session()

    def _update_security_badge(self, url: str) -> None:
        if url.startswith("https://"):
            self.sec_label.setText("🔒")
        elif url.startswith("http://"):
            self.sec_label.setText("⚠️")
        else:
            self.sec_label.setText("🔍")

    def _update_star_icon(self, url: str) -> None:
        self.star_act.setText("★" if self.db.is_bookmarked(url) else "☆")

    def _toggle_bookmark(self) -> None:
        v = self._current_view()
        if not v:
            return
        u = v.url().toString()
        if not u or u.startswith("nimact://"):
            return
        self.db.toggle_bookmark(v.title(), u, toolbar=True)
        self._update_star_icon(u)
        self._refresh_bookmarks_bar()

    def _refresh_bookmarks_bar(self) -> None:
        self.bookmarks_bar.clear()
        show_bar = self.db.get_setting("show_bookmarks_bar", "1") == "1"
        self.bookmarks_bar.setVisible(show_bar)
        if not show_bar:
            return
        for bm in self.db.get_bookmarks()[:12]:
            act = QAction(bm["title"][:20], self)
            act.triggered.connect(lambda checked=False, url=bm["url"]: self.navigate_current(url))
            self.bookmarks_bar.addAction(act)

    def _go_home(self) -> None:
        self.navigate_current("nimact://private" if self.private_mode else "nimact://home")

    def _show_security_info(self) -> None:
        v = self._current_view()
        u = v.url().toString() if v else ""
        msg = "Encrypted HTTPS connection" if u.startswith("https://") else "Unencrypted or internal page"
        QMessageBox.information(self, "Connection Security", f"URL: {u}\nStatus: {msg}")

    def _tab_context_menu(self, pos: QPoint) -> None:
        idx = self.tabs.tabBar().tabAt(pos)
        if idx < 0:
            return
        v = self.tabs.widget(idx)
        menu = QMenu(self)
        menu.addAction("Duplicate Tab", lambda: self.add_tab(v.url().toString()))
        menu.addAction("Mute/Unmute Tab", lambda: v.page().setAudioMuted(not v.page().isAudioMuted()))
        menu.addAction("Close Tab", lambda: self.close_tab(idx))
        menu.exec(self.tabs.tabBar().mapToGlobal(pos))

    def _toggle_find_bar(self) -> None:
        self.find_bar.setVisible(not self.find_bar.isVisible())
        if self.find_bar.isVisible():
            self.find_input.setFocus()

    def _find_text(self, text: str) -> None:
        v = self._current_view()
        if v:
            v.findText(text)

    def _save_pdf(self) -> None:
        v = self._current_view()
        if not v:
            return
        path, _ = QFileDialog.getSaveFileName(self, "Save Page as PDF", "page.pdf", "PDF Files (*.pdf)")
        if path:
            v.page().printToPdf(path)

    def _open_devtools(self) -> None:
        v = self._current_view()
        if not v:
            return
        dock = QDockWidget("NIMACT Developer Tools", self)
        dev_view = QWebEngineView()
        v.page().setDevToolsPage(dev_view.page())
        dock.setWidget(dev_view)
        self.addDockWidget(Qt.BottomDockWidgetArea, dock)

    def _handle_download(self, download: QWebEngineDownloadRequest) -> None:
        dl_dir = Path(self.db.get_setting("download_dir", str(Path.home() / "Downloads" / "NIMACT")))
        dl_dir.mkdir(parents=True, exist_ok=True)
        fname = download.downloadFileName() or "download.bin"
        target = dl_dir / fname
        counter = 1
        while target.exists():
            target = dl_dir / f"{Path(fname).stem} ({counter}){Path(fname).suffix}"
            counter += 1
        download.setDownloadDirectory(str(dl_dir))
        download.setDownloadFileName(target.name)
        dl_id = self.db.record_download(target.name, download.url().toString(), str(target))
        download.receivedBytesChanged.connect(
            lambda: self.db.update_download(dl_id, download.receivedBytes(), download.totalBytes(), "DOWNLOADING")
        )
        download.stateChanged.connect(
            lambda st: self.db.update_download(
                dl_id,
                download.receivedBytes(),
                download.totalBytes(),
                "COMPLETED" if st == QWebEngineDownloadRequest.DownloadCompleted else "FAILED",
            )
        )
        download.accept()

    def _on_settings_applied(self) -> None:
        self._apply_profile_settings()
        self._refresh_bookmarks_bar()

    def _save_session(self) -> None:
        if self.private_mode:
            return
        snapshot = []
        for i in range(self.tabs.count()):
            w = self.tabs.widget(i)
            if isinstance(w, QWebEngineView):
                snapshot.append({
                    "tab_id": w.property("tab_id") or str(i),
                    "title": self.tabs.tabText(i),
                    "url": w.property("current_nimact_url") or w.url().toString(),
                    "is_pinned": bool(w.property("pinned")),
                    "is_muted": w.page().isAudioMuted(),
                    "is_active": i == self.tabs.currentIndex(),
                })
        self.db.save_session_tabs(snapshot)


def main() -> int:
    app = QApplication(sys.argv)
    app.setApplicationName("NIMACT Browser")
    app.setOrganizationName("NIMACT")
    app.setApplicationVersion("1.0.0")
    db = BrowserDatabase()
    win = NimactBrowserWindow(db=db, private_mode=False)
    win.show()
    return app.exec()


if __name__ == "__main__":
    sys.exit(main())
