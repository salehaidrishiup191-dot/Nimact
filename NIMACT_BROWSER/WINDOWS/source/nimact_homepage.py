"""
NIMACT Browser - Chrome-inspired Homepage & Private Start Page HTML Generator
"""

from __future__ import annotations

import datetime
import html
from typing import Dict, List, Optional


def render_homepage_html(
    shortcuts: List[Dict],
    frequent_sites: List[Dict],
    weather: Optional[Dict[str, str]],
    engine_name: str,
    dark_mode: bool = False,
    private_mode: bool = False,
) -> str:
    now = datetime.datetime.now()
    time_str = now.strftime("%H:%M")
    date_str = now.strftime("%A, %B %d")

    if private_mode:
        return f"""<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<title>NIMACT Private Browsing</title>
<style>
  body {{
    margin: 0; font-family: 'Segoe UI', system-ui, sans-serif;
    background: #11131C; color: #EAEFFF;
    display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 100vh;
  }}
  .card {{
    max-width: 600px; background: #1C1F2E; border-radius: 20px; padding: 32px;
    border: 1px solid #364063; box-shadow: 0 18px 40px rgba(0,0,0,0.45);
  }}
  h1 {{ margin-top: 0; color: #B794F4; }}
  .search {{
    width: 100%; padding: 14px 18px; border-radius: 28px; border: 1px solid #4C5680;
    background: #121521; color: #FFFFFF; font-size: 15px; box-sizing: border-box; margin: 16px 0;
  }}
  p, li {{ color: #A8B1D1; line-height: 1.55; font-size: 14px; }}
</style>
</head>
<body>
  <div class="card">
    <h1>NIMACT Private Mode</h1>
    <p>Separate ephemeral session • Zero local history saved</p>
    <form onsubmit="event.preventDefault(); window.location.href='nimact://navigate?q='+encodeURIComponent(document.getElementById('q').value);">
      <input id="q" class="search" type="text" placeholder="Search {html.escape(engine_name)} privately or enter URL..." autofocus />
    </form>
    <ul>
      <li>NIMACT deletes private tabs, cookies, and temporary storage when this window closes.</li>
      <li>Private mode does <strong>not</strong> hide your activity from visited websites, network administrators, or your ISP.</li>
    </ul>
  </div>
</body>
</html>"""

    bg = "#0C101E" if dark_mode else "#F7F8FC"
    card_bg = "#13182A" if dark_mode else "#FFFFFF"
    text = "#EAEFFF" if dark_mode else "#141829"
    muted = "#A8B1D1" if dark_mode else "#474E6B"
    border = "#2D3656" if dark_mode else "#DCE2F2"

    shortcut_cards = []
    for s in shortcuts:
        letter = html.escape((s["title"] or "W")[:1].upper())
        title = html.escape(s["title"])
        url = html.escape(s["url"], quote=True)
        accent = html.escape(s.get("accent_hex", "#2451E8"), quote=True)
        shortcut_cards.append(
            f'<a class="tile" href="{url}"><div class="dot" style="background:{accent}">{letter}</div><span>{title}</span></a>'
        )

    freq_html = ""
    if frequent_sites:
        freq_items = "".join(
            f'<a class="freq" href="{html.escape(f["url"], quote=True)}">{html.escape(f["title"][:28])}</a>'
            for f in frequent_sites[:5]
        )
        freq_html = f'<div class="section"><h3>Frequently Visited</h3><div class="chips">{freq_items}</div></div>'

    weather_badge = (
        f'<div class="weather">{html.escape(weather["temp_c"])} • Local Weather</div>'
        if weather
        else ""
    )

    return f"""<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<title>NIMACT Browser</title>
<style>
  body {{
    margin: 0; font-family: 'Segoe UI', system-ui, sans-serif;
    background: {bg}; color: {text}; min-height: 100vh;
  }}
  .hero {{
    background: linear-gradient(135deg, #162660 0%, #2451E8 52%, #6D4AFF 100%);
    color: #FFFFFF; padding: 34px 40px 48px;
  }}
  .hero-top {{
    max-width: 860px; margin: 0 auto; display: flex; justify-content: space-between; align-items: center;
  }}
  .clock {{ font-size: 40px; font-weight: 700; letter-spacing: -1px; }}
  .date {{ font-size: 14px; opacity: 0.85; }}
  .weather {{
    background: rgba(255,255,255,0.16); padding: 8px 16px; border-radius: 20px; font-size: 13px;
  }}
  .brand {{ max-width: 860px; margin: 20px auto 0; }}
  .brand h1 {{ margin: 0; font-size: 28px; }}
  .brand p {{ margin: 4px 0 0; opacity: 0.85; font-size: 14px; }}
  .container {{ max-width: 860px; margin: -24px auto 40px; padding: 0 24px; }}
  .search-box {{
    display: flex; background: {card_bg}; border: 1px solid {border}; border-radius: 28px;
    padding: 6px 16px; box-shadow: 0 12px 28px rgba(20,24,41,0.12);
  }}
  .search-box input {{
    flex: 1; border: none; outline: none; background: transparent; color: {text}; font-size: 16px; padding: 10px 6px;
  }}
  .search-box button {{
    background: #2451E8; color: white; border: none; border-radius: 20px; padding: 10px 20px;
    font-weight: 600; cursor: pointer;
  }}
  .section {{ margin-top: 26px; }}
  .section h3 {{ font-size: 15px; color: {muted}; margin-bottom: 12px; }}
  .grid {{ display: flex; flex-wrap: wrap; gap: 14px; }}
  .tile {{
    width: 104px; padding: 14px 10px; background: {card_bg}; border: 1px solid {border};
    border-radius: 16px; text-decoration: none; color: {text};
    display: flex; flex-direction: column; align-items: center; gap: 8px; font-size: 13px;
  }}
  .tile:hover {{ border-color: #6D4AFF; }}
  .dot {{
    width: 42px; height: 42px; border-radius: 50%; color: white; font-weight: 700; font-size: 18px;
    display: flex; align-items: center; justify-content: center;
  }}
  .chips {{ display: flex; flex-wrap: wrap; gap: 8px; }}
  .freq {{
    padding: 8px 14px; border-radius: 18px; background: {card_bg}; border: 1px solid {border};
    text-decoration: none; color: {text}; font-size: 13px;
  }}
</style>
</head>
<body>
  <div class="hero">
    <div class="hero-top">
      <div>
        <div class="clock">{time_str}</div>
        <div class="date">{date_str}</div>
      </div>
      {weather_badge}
    </div>
    <div class="brand">
      <h1>NIMACT Browser</h1>
      <p>Chromium Qt WebEngine • Fast, Private &amp; Encrypted</p>
    </div>
  </div>
  <div class="container">
    <form class="search-box" onsubmit="event.preventDefault(); window.location.href='nimact://navigate?q='+encodeURIComponent(document.getElementById('q').value);">
      <input id="q" type="text" placeholder="Search {html.escape(engine_name)} or enter website URL..." autofocus />
      <button type="submit">Search</button>
    </form>
    <div class="section">
      <h3>Shortcuts</h3>
      <div class="grid">{"".join(shortcut_cards)}</div>
    </div>
    {freq_html}
  </div>
</body>
</html>"""
