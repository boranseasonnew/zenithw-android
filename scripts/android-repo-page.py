"""Publish a static subscription page next to the signed repositories."""
from pathlib import Path
import sys

out = Path(sys.argv[1])
fingerprint, version = sys.argv[2:]
base = 'https://boranseasonnew.github.io/zenithw-android'
cards = []
for abi, label in [('arm64-v8a', 'Most recent phones'), ('armeabi-v7a', '32-bit ARM'), ('x86_64', 'Intel / AMD')]:
    url = f'{base}/{abi}/fdroid/repo?fingerprint={fingerprint}'
    cards.append(f'''<article><h2>{abi}</h2><p>{label}</p>
    <img alt="{abi} repository QR code" width="205" height="205" src="{abi}/fdroid/qr.png">
    <p><a href="{url.replace('https:', 'fdroidrepos:')}">Add to F-Droid</a></p>
    <code>{url}</code></article>''')
(out / 'index.html').write_text(f'''<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>ZenithW · Android repositories</title>
<style>
body{{background:#17161b;color:#fff4e5;font:1rem/1.55 system-ui;margin:5vh auto;padding:0 5%;max-width:70rem}}
h1,h2,p{{margin:.5rem 0}}a{{color:#dcc6ff}}main{{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,18rem),1fr));gap:1rem;margin:2rem auto}}
article{{background:#28242f;padding:1.3rem;border-radius:1.5rem}}img{{border-radius:.8rem;max-width:100%;height:auto;image-rendering:pixelated}}
article a{{display:inline-block;background:#d7bfff;color:#21162f;padding:.75rem 1.2rem;border-radius:1rem;text-decoration:none;font-weight:650}}
code{{display:block;overflow-wrap:anywhere;user-select:all;color:#d6ccdf}}
</style><h1>ZenithW for Android · {version}</h1>
<p>This independent repository distributes the original signed GitHub APKs. It is separate from the official F-Droid catalog. Optional engine updates remain available.</p>
<p>Choose one architecture. In F-Droid, open Settings → Repositories → + and scan the QR code or paste the full address below it.</p>
<main>{''.join(cards)}</main>
<p>Repository signing fingerprint</p><code>{fingerprint}</code>
<p><a href="https://zenithw.space/downloads#android">All Android downloads</a> · <a href="https://github.com/boranseasonnew/zenithw-android">Source code</a></p></html>''',encoding='utf-8')
