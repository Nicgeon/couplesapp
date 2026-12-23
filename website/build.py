#!/usr/bin/env python3
"""Baut die Website aus den Markdown-Dateien des Repos.

Ausgabe nach `_site/`: die Landingpage als `index.html`, jede Doku-Seite im selben Dämmerlicht-Stil
mit Seitenleiste. Läuft lokal (`python3 website/build.py`) und im GitHub-Actions-Workflow `pages.yml`.
Braucht nur das Paket `markdown` (der Workflow installiert es). Eine Änderung an einer `.md`-Datei
im Repo erscheint beim nächsten Push von selbst auf der Website.
"""
import html
import os
import re
import shutil
import markdown

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "_site")
REPO_URL = "https://github.com/Nicgeon/couplesapp"

# Welche Markdown-Dateien gerendert werden und wohin (Quelle im Repo -> Pfad in _site).
# Die Seitenleiste zeigt nur, was in NAV steht; EXTRA-Seiten sind nur über Links erreichbar.
NAV = [
    ("Die App nutzen", [
        ("docs/nutzung/installation.md", "docs/nutzung/installation.html", "Installieren & einrichten"),
        ("docs/nutzung/funktionen.md", "docs/nutzung/funktionen.html", "Funktionen"),
        ("docs/nutzung/daten-und-updates.md", "docs/nutzung/daten-und-updates.html", "Daten & Updates"),
        ("docs/nutzung/hilfe.md", "docs/nutzung/hilfe.html", "Wenn etwas nicht klappt"),
    ]),
    ("Den Server betreiben", [
        ("docs/hosting/installation.md", "docs/hosting/installation.html", "Server aufsetzen"),
        ("docs/hosting/konfiguration.md", "docs/hosting/konfiguration.html", "Konfiguration"),
        ("docs/hosting/betrieb.md", "docs/hosting/betrieb.html", "Betrieb"),
        ("docs/hosting/hilfe.md", "docs/hosting/hilfe.html", "Wenn etwas nicht klappt"),
        ("backend/README.md", "docs/referenz.html", "Referenz des Servers"),
    ]),
    ("Entwickeln", [
        ("docs/entwicklung/README.md", "docs/entwicklung/index.html", "Aufbau & Bauen"),
        ("docs/entwicklung/veroeffentlichen.md", "docs/entwicklung/veroeffentlichen.html", "Veröffentlichen"),
        ("docs/NAVIGATION.md", "docs/navigation.html", "Navigation der App"),
    ]),
    ("Hintergrund", [
        ("docs/versionen.md", "docs/versionen.html", "Versionen"),
        ("docs/FORSCHUNG.md", "docs/forschung.html", "Was Beziehungen trägt"),
        ("docs/privacy.de.md", "docs/datenschutz.html", "Datenschutz"),
        ("ROADMAP.md", "docs/roadmap.html", "Roadmap"),
    ]),
]
# Übersichtsseite der Doku
DOCS_INDEX = ("docs/README.md", "docs/index.html", "Dokumentation")
# Zusätzlich gerendert, aber nicht in der Seitenleiste
EXTRA = [
    ("docs/privacy.en.md", "docs/privacy-en.html", "Privacy (English)"),
    ("SECURITY.md", "docs/sicherheit.html", "Sicherheit"),
    ("THIRD_PARTY_NOTICES.md", "docs/third-party-notices.html", "Drittanbieter-Lizenzen"),
    ("README.md", "index.html", "Start"),  # Repo-README -> Landingpage (Links darauf führen nach Hause)
]

# Repo-Pfad -> Ausgabepfad, für das Umschreiben der Links
PAGEMAP = {}
for _grp, items in NAV:
    for src, dst, _t in items:
        PAGEMAP[src] = dst
for src, dst, _t in [DOCS_INDEX] + EXTRA:
    PAGEMAP[src] = dst

CSS = """
:root{color-scheme:dark;
 --bg:#17112e;--bg2:#201646;--ink:#f6efe2;--muted:#c9bfe6;--faint:#9a8fc4;
 --honey:#f2b75b;--rose:#f28ba8;--lilac:#b79cff;--cream:#fff3d0;
 --card:#211a44;--card2:#2a2152;--line:#392f66;--codebg:#120d26;
 --display:"Bricolage Grotesque",system-ui,sans-serif;--body:"Figtree",system-ui,sans-serif}
*{box-sizing:border-box;min-width:0}
html{scroll-padding-top:80px}
body{margin:0;background:var(--bg);color:var(--ink);font:16.5px/1.7 var(--body);-webkit-font-smoothing:antialiased}
img{max-width:100%;height:auto}
a{color:var(--lilac);text-decoration:none}
a:hover{text-decoration:underline}
/* Kopfzeile */
.top{position:sticky;top:0;z-index:30;display:flex;align-items:center;gap:14px;
 padding:12px max(18px,env(safe-area-inset-left,0px));
 background:color-mix(in srgb,var(--bg) 82%,transparent);backdrop-filter:blur(12px);border-bottom:1px solid var(--line)}
.top .brand{display:flex;align-items:center;gap:10px;font-family:var(--display);font-weight:800;font-size:19px;color:var(--ink)}
.top .brand:hover{text-decoration:none}
.top .brand svg{width:28px;height:28px}
.top .sp{flex:1}
.top a.t{color:var(--muted);font-weight:500;font-size:15px}
.menu-btn{display:none;background:none;border:1px solid var(--line);color:var(--ink);border-radius:10px;width:42px;height:42px;font-size:20px;cursor:pointer}
/* Gerüst */
.shell{display:grid;grid-template-columns:270px minmax(0,1fr);gap:0;max-width:1240px;margin:0 auto}
nav.side{border-right:1px solid var(--line);padding:26px 18px 60px;align-self:start;position:sticky;top:61px;max-height:calc(100vh - 61px);overflow-y:auto}
nav.side h4{font:600 12px/1 var(--body);letter-spacing:.13em;text-transform:uppercase;color:var(--faint);margin:22px 0 9px}
nav.side h4:first-child{margin-top:0}
nav.side a{display:block;color:var(--muted);padding:7px 11px;border-radius:9px;font-size:15px;line-height:1.3}
nav.side a:hover{background:color-mix(in srgb,var(--lilac) 12%,transparent);text-decoration:none;color:var(--ink)}
nav.side a.active{background:color-mix(in srgb,var(--lilac) 16%,transparent);color:var(--ink);font-weight:600}
main{padding:clamp(26px,4vw,52px) max(18px,env(safe-area-inset-left,0px)) 80px;max-width:820px}
/* Inhalt */
.content h1{font:800 clamp(30px,5vw,42px)/1.08 var(--display);letter-spacing:-.01em;margin:0 0 6px}
.content h2{font:700 26px/1.2 var(--display);margin:46px 0 14px;padding-top:8px}
.content h3{font:700 19px/1.3 var(--body);margin:30px 0 8px}
.content p,.content li{color:var(--ink)}
.content a{color:var(--honey)}
.content ul,.content ol{padding-left:22px}
.content li{margin:5px 0}
.content code{background:color-mix(in srgb,var(--lilac) 14%,transparent);padding:2px 6px;border-radius:6px;font:14px/1.5 ui-monospace,Menlo,Consolas,monospace;overflow-wrap:anywhere}
.content pre{background:var(--codebg);border:1px solid var(--line);border-radius:14px;padding:16px 18px;overflow-x:auto}
.content pre code{background:none;padding:0;color:#d7cffa;font-size:13.5px;line-height:1.75}
.content blockquote{margin:18px 0;padding:12px 18px;border-left:3px solid var(--honey);background:var(--card);border-radius:0 12px 12px 0;color:var(--muted)}
.content img{border-radius:14px;border:1px solid var(--line)}
.content hr{border:0;border-top:1px solid var(--line);margin:34px 0}
.tablewrap{overflow-x:auto;margin:16px 0}
.content table{border-collapse:collapse;width:100%;font-size:15px}
.content th,.content td{text-align:left;padding:10px 13px;border-bottom:1px solid var(--line);vertical-align:top}
.content th{color:var(--faint);font-weight:600;font-size:13px;letter-spacing:.03em;text-transform:uppercase}
.content tr:last-child td{border-bottom:0}
.content table code{white-space:nowrap}
.crumb{color:var(--faint);font-size:14px;margin-bottom:20px}
.crumb a{color:var(--muted)}
.pagefoot{margin-top:60px;padding-top:22px;border-top:1px solid var(--line);display:flex;flex-wrap:wrap;gap:14px;color:var(--faint);font-size:14px}
.pagefoot a{color:var(--muted)}
.pagefoot .sp{flex:1}
@media(max-width:820px){
 .shell{grid-template-columns:1fr}
 nav.side{position:fixed;inset:61px 0 auto 0;z-index:25;max-height:calc(100vh - 61px);border-right:0;border-bottom:1px solid var(--line);background:var(--bg);display:none}
 nav.side.open{display:block}
 .menu-btn{display:block}
}
:focus-visible{outline:2px solid var(--lilac);outline-offset:2px;border-radius:6px}
"""

LAMPS = ('<svg viewBox="0 0 108 108" aria-hidden="true"><g transform="rotate(-7 36 20)">'
 '<line x1="36" y1="20" x2="36" y2="39" stroke="#b79cff" stroke-width="1.6" stroke-linecap="round"/>'
 '<g transform="translate(36,38) scale(0.3158)"><path d="M-38 42 Q-38 2 0 0 Q38 2 38 42 Z" fill="#f2b75b"/>'
 '<ellipse cx="0" cy="42" rx="38" ry="5.5" fill="#fff3d0"/><circle cx="0" cy="49" r="8.5" fill="#fff3d0"/></g></g>'
 '<g transform="rotate(7 72 20)"><line x1="72" y1="20" x2="72" y2="39" stroke="#b79cff" stroke-width="1.6" stroke-linecap="round"/>'
 '<g transform="translate(72,38) scale(0.3158)"><path d="M-38 42 Q-38 2 0 0 Q38 2 38 42 Z" fill="#f28ba8"/>'
 '<ellipse cx="0" cy="42" rx="38" ry="5.5" fill="#fff3d0"/><circle cx="0" cy="49" r="8.5" fill="#fff3d0"/></g></g>'
 '<path transform="translate(54,70) scale(0.4444)" d="M0 12 C-18 0 -18 -14 -8 -15 C-3.5 -15.4 -1 -13 0 -10.5 '
 'C1 -13 3.5 -15.4 8 -15 C18 -14 18 0 0 12Z" fill="#ffd9b0"/></svg>')


def rel(from_out, to_out):
    """Relativer Link von einer Ausgabedatei zur anderen (Pages liegt unter /couplesapp/)."""
    r = os.path.relpath(os.path.dirname(os.path.join(OUT, to_out)), os.path.dirname(os.path.join(OUT, from_out)))
    p = (to_out if r == "." else r + "/" + os.path.basename(to_out)) if r != os.path.dirname(to_out) else to_out
    p = os.path.relpath(os.path.join(OUT, to_out), os.path.dirname(os.path.join(OUT, from_out)))
    return p.replace(os.sep, "/")


def rewrite_link(target, src_path, out_path, images):
    """Einen Markdown-Linkziel umschreiben: interne .md-Links auf die gerenderten Seiten, Bilder kopieren, sonst GitHub."""
    if re.match(r"^(https?:|mailto:|tel:|#)", target):
        return target
    anchor = ""
    if "#" in target:
        target, anchor = target.split("#", 1)
        anchor = "#" + anchor
    if not target:
        return anchor or "#"
    repo_path = os.path.normpath(os.path.join(os.path.dirname(src_path), target)).replace(os.sep, "/")
    if repo_path in PAGEMAP:
        return rel(out_path, PAGEMAP[repo_path]) + anchor
    low = repo_path.lower()
    if low.endswith((".png", ".jpg", ".jpeg", ".webp", ".svg", ".gif")):
        name = os.path.basename(repo_path)
        images.add(repo_path)
        return rel(out_path, "img/" + name) + anchor
    # alles andere: auf GitHub zeigen
    full = os.path.join(ROOT, repo_path)
    kind = "tree" if os.path.isdir(full) else "blob"
    return f"{REPO_URL}/{kind}/main/{repo_path}{anchor}"


def slugify(text):
    t = re.sub(r"<[^>]+>", "", text).strip().lower()
    t = t.replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    t = re.sub(r"[^a-z0-9]+", "-", t).strip("-")
    return t or "abschnitt"


def render_page(src_path, out_path, title, images):
    raw = open(os.path.join(ROOT, src_path), encoding="utf-8").read()
    md = markdown.Markdown(extensions=["tables", "fenced_code", "sane_lists", "attr_list", "toc"],
                           extension_configs={"toc": {"slugify": lambda v, s: slugify(v)}})
    body = md.convert(raw)
    # Links und Bilder umschreiben
    def sub_href(m):
        return 'href="%s"' % rewrite_link(m.group(1), src_path, out_path, images)
    def sub_src(m):
        return 'src="%s"' % rewrite_link(m.group(1), src_path, out_path, images)
    body = re.sub(r'href="([^"]+)"', sub_href, body)
    body = re.sub(r'src="([^"]+)"', sub_src, body)
    # Tabellen scrollbar einpacken
    body = body.replace("<table>", '<div class="tablewrap"><table>').replace("</table>", "</table></div>")
    # erste H1 als Seitentitel herausnehmen (steht sonst doppelt)
    h1 = re.search(r"<h1[^>]*>(.*?)</h1>", body, re.S)
    page_title = re.sub(r"<[^>]+>", "", h1.group(1)).strip() if h1 else title
    body = re.sub(r"<h1[^>]*>.*?</h1>", "", body, count=1, flags=re.S)
    # die erste Zeile „[Doku-Übersicht] · …“ wird zur Brotkrume oben
    home = rel(out_path, "index.html")
    docs = rel(out_path, "docs/index.html")
    is_docs_index = out_path == DOCS_INDEX[1]
    crumb = (f'<a href="{home}">Start</a> › {html.escape(page_title)}' if is_docs_index
             else f'<a href="{home}">Start</a> › <a href="{docs}">Dokumentation</a> › {html.escape(page_title)}')
    tmpl = f"""<!doctype html>
<html lang="de">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="description" content="{html.escape(page_title)} — Dokumentation der CouplesApp.">
<title>{html.escape(page_title)} · CouplesApp</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,700;12..96,800&family=Figtree:wght@400;500;600&display=swap" rel="stylesheet">
<link rel="stylesheet" href="{rel(out_path,'docs.css')}">
</head>
<body>
<header class="top">
  <a class="brand" href="{home}">{LAMPS}CouplesApp</a>
  <span class="sp"></span>
  <a class="t" href="{home}">Start</a>
  <a class="t" href="{REPO_URL}" target="_blank" rel="noopener">GitHub</a>
  <button class="menu-btn" aria-label="Menü" aria-expanded="false" onclick="var n=document.getElementById('side');n.classList.toggle('open');this.setAttribute('aria-expanded',n.classList.contains('open'))">☰</button>
</header>
<div class="shell">
  {sidebar(out_path)}
  <main>
    <article class="content">
      <p class="crumb">{crumb}</p>
      <h1>{html.escape(page_title)}</h1>
      {body}
      <div class="pagefoot">
        <a href="{REPO_URL}/blob/main/{src_path}" target="_blank" rel="noopener">Diese Seite auf GitHub bearbeiten</a>
        <span class="sp"></span>
        <a href="{docs}">Zur Doku-Übersicht</a>
      </div>
    </article>
  </main>
</div>
</body>
</html>
"""
    dst = os.path.join(OUT, out_path)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    open(dst, "w", encoding="utf-8").write(tmpl)


def sidebar(out_path):
    parts = ['<nav class="side" id="side">']
    docs_index = rel(out_path, DOCS_INDEX[1])
    cur = "active" if out_path == DOCS_INDEX[1] else ""
    parts.append(f'<h4>Übersicht</h4><a class="{cur}" href="{docs_index}">Dokumentation</a>')
    for group, items in NAV:
        parts.append(f"<h4>{html.escape(group)}</h4>")
        for src, dst, label in items:
            active = "active" if dst == out_path else ""
            parts.append(f'<a class="{active}" href="{rel(out_path,dst)}">{html.escape(label)}</a>')
    parts.append("</nav>")
    return "\n".join(parts)


def main():
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    os.makedirs(OUT)
    images = set()
    # Doku-Seiten
    pages = [DOCS_INDEX] + [it for _g, items in NAV for it in items] + [e for e in EXTRA if e[1] != "index.html"]
    seen = set()
    for src, dst, title in pages:
        if dst in seen:
            continue
        seen.add(dst)
        render_page(src, dst, title, images)
    # Landingpage
    shutil.copy(os.path.join(ROOT, "website", "landing.html"), os.path.join(OUT, "index.html"))
    # gemeinsames CSS
    open(os.path.join(OUT, "docs.css"), "w", encoding="utf-8").write(CSS)
    # Bilder: Screenshots der Landingpage + alle in der Doku verlinkten
    imgdir = os.path.join(OUT, "img")
    os.makedirs(imgdir, exist_ok=True)
    for n in os.listdir(os.path.join(ROOT, "docs", "images")):
        if n.lower().endswith((".png", ".jpg", ".jpeg", ".webp", ".svg", ".gif")):
            shutil.copy(os.path.join(ROOT, "docs", "images", n), os.path.join(imgdir, n))
    for repo_path in images:
        full = os.path.join(ROOT, repo_path)
        if os.path.isfile(full):
            shutil.copy(full, os.path.join(imgdir, os.path.basename(repo_path)))
    # GitHub Pages soll Jekyll nicht dazwischenfunken
    open(os.path.join(OUT, ".nojekyll"), "w").write("")
    n = sum(len(files) for _, _, files in os.walk(OUT))
    print(f"Website gebaut nach {OUT}: {n} Dateien, {len(seen)} Doku-Seiten.")


if __name__ == "__main__":
    main()
