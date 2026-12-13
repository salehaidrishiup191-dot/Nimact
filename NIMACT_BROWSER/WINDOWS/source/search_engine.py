"""
NIMACT Browser - Search Engine Routing, URL Detection, Weather & Bookmark HTML Helpers
"""

from __future__ import annotations

import html
import json
import re
import urllib.parse
import urllib.request
from typing import Dict, List, Optional

SEARCH_ENGINES = {
    "google": "https://www.google.com/search?q={q}",
    "bing": "https://www.bing.com/search?q={q}",
    "yahoo": "https://search.yahoo.com/search?p={q}",
    "duckduckgo": "https://duckduckgo.com/?q={q}",
}

_IPV4_RE = re.compile(r"^\d{1,3}(\.\d{1,3}){3}(:\d+)?(/.*)?$")
_LOCALHOST_RE = re.compile(r"^localhost(:\d+)?(/.*)?$", re.IGNORECASE)
_DOMAIN_RE = re.compile(r"^[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(:\d+)?(/.*)?$")


def resolve_omnibox_input(raw_text: str, engine: str = "google", custom_template: str = "") -> str:
    text = raw_text.strip()
    if not text:
        return "nimact://home"
    if text.startswith("nimact://") or text == "about:blank":
        return text
    if text.lower().startswith(("http://", "https://", "file://")):
        return text
    if " " not in text and (
        _IPV4_RE.match(text) or _LOCALHOST_RE.match(text) or _DOMAIN_RE.match(text)
    ):
        scheme = "http://" if (_IPV4_RE.match(text) or _LOCALHOST_RE.match(text)) else "https://"
        return f"{scheme}{text}"

    encoded = urllib.parse.quote_plus(text)
    if engine == "custom" and custom_template.strip():
        if "%s" in custom_template:
            return custom_template.replace("%s", encoded)
        return f"{custom_template}{encoded}"
    template = SEARCH_ENGINES.get(engine.lower(), SEARCH_ENGINES["google"])
    return template.format(q=encoded)


def fetch_search_suggestions(query: str) -> List[str]:
    if len(query.strip()) < 2:
        return []
    try:
        q = urllib.parse.urlencode({"client": "firefox", "q": query.strip()})
        req = urllib.request.Request(
            f"https://suggestqueries.google.com/complete/search?{q}",
            headers={"User-Agent": "NIMACT-Browser/1.0"},
        )
        with urllib.request.urlopen(req, timeout=3) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            if isinstance(data, list) and len(data) >= 2:
                return [str(x) for x in data[1][:6]]
    except Exception:
        pass
    return []


def fetch_weather_snapshot(lat: float = 37.7749, lon: float = -122.4194) -> Optional[Dict[str, str]]:
    try:
        q = urllib.parse.urlencode({"latitude": lat, "longitude": lon, "current": "temperature_2m,weather_code"})
        with urllib.request.urlopen(f"https://api.open-meteo.com/v1/forecast?{q}", timeout=3) as resp:
            cur = json.loads(resp.read().decode("utf-8")).get("current", {})
            return {
                "temp_c": f"{round(float(cur.get('temperature_2m', 20)))}°C",
                "code": str(cur.get("weather_code", 0)),
            }
    except Exception:
        pass
    return None


def export_bookmarks_html(bookmarks: List[Dict]) -> str:
    lines = [
        "<!DOCTYPE NETSCAPE-Bookmark-file-1>",
        '<META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">',
        "<TITLE>NIMACT Browser Bookmarks</TITLE>",
        "<H1>Bookmarks</H1>",
        "<DL><p>",
    ]
    for bm in bookmarks:
        safe_url = html.escape(bm["url"], quote=True)
        safe_title = html.escape(bm["title"])
        lines.append(f'    <DT><A HREF="{safe_url}">{safe_title}</A>')
    lines.append("</DL><p>")
    return "\n".join(lines)


def parse_bookmarks_html(raw_html: str) -> List[Dict[str, str]]:
    pattern = re.compile(r'<A\s+[^>]*HREF=["\']([^"\']+)["\'][^>]*>(.*?)</A>', re.IGNORECASE | re.DOTALL)
    results = []
    for match in pattern.finditer(raw_html):
        url = match.group(1).strip()
        title = re.sub(r"<[^>]+>", "", match.group(2)).strip() or url
        if url.startswith(("http://", "https://")):
            results.append({"title": title, "url": url})
    return results
