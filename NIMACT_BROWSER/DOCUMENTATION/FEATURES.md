# NIMACT Browser Features & Extension Documentation

## Core Capabilities
- **Engines:** Chromium-based Android WebView (Android) and Chromium Qt WebEngine (Windows).
- **Search:** Google (default), Bing, Yahoo, DuckDuckGo, Custom `%s` template, live search suggestions, history suggestions, voice search (Android), Find-in-Page.
- **Tabs:** Multi-tab, New/Close/Duplicate/Reopen Closed, Pin, Mute, Reorder, Tab Groups (name + color), Session Restore, Private/Incognito isolation, Multi-window (Windows).
- **Bookmarks & History:** Folders, Toolbar, Netscape HTML Import/Export, date-grouped History with bulk deletion.
- **Downloads:** Streaming downloads with progress, Pause/Resume (HTTP Range), Cancel, Retry, duplicate filename handling, notifications.
- **Vault & Privacy:** Android Keystore / Windows DPAPI AES-256-GCM Password & Autofill Vault, Master Passphrase lock, HTTPS inspection, SSL blocking on errors, per-site permissions, Clear Browsing Data.
- **Advanced Tools:** Desktop/Mobile mode, Zoom, Fullscreen, Reader Mode, Page Translation, Print/Save as PDF, Save Webpage Archive, View Page Source, Developer Console / DevTools.

## Extension Developer Architecture & Honest Platform Notes
- **Android WebView:** Android WebView does not support Chrome Web Store `.crx` extension binaries or `chrome.tabs` / `chrome.webRequest` service workers. NIMACT implements a transparent UserScript & Content-Script Extension Engine injecting user-approved JavaScript payloads matched by host pattern with explicit permission summaries.
- **Windows Qt WebEngine:** Uses `QWebEngineScript` (`DocumentReady` / `MainWorld`) for UserScripts and content blockers; full Chrome Web Store `.crx` APIs are not supported by Qt WebEngine.
