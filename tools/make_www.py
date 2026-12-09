#!/usr/bin/env python3
"""Make the app's page (app/src/main/assets/www) from the web version (web/).

Run after changing web/index.html or web/voice/*, then commit and push.
Phones on Wi-Fi download the new page by themselves, because version.txt goes up.
"""
import base64, json, os, pathlib

root = pathlib.Path(__file__).resolve().parent.parent
web = root / 'web'
www = root / 'app/src/main/assets/www'
www.mkdir(parents=True, exist_ok=True)

html = (web / 'index.html').read_text(encoding='utf-8')
html = html.replace('<link rel="preconnect" href="https://fonts.googleapis.com">\n', '')
html = html.replace(
    '<link href="https://fonts.googleapis.com/css2?family=Andika:wght@400;700&family=Baloo+2:wght@600;800&display=swap" rel="stylesheet">',
    '<link href="fonts/fonts.css" rel="stylesheet">\n<script>window.SKAITUKAS_APP=1</script>\n<script src="voice/vladas.js"></script>')

j = json.loads((web / 'voice/vladas.json').read_text(encoding='utf-8'))
b = base64.b64encode((web / 'voice/vladas.mp3').read_bytes()).decode()
voice = 'window.VLADAS={j:' + json.dumps(j, ensure_ascii=False) + ',b:"' + b + '"};'

changed = False
for rel, text in (('index.html', html), ('voice/vladas.js', voice)):
    p = www / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    if not p.exists() or p.read_text(encoding='utf-8') != text:
        p.write_text(text, encoding='utf-8')
        changed = True

files = sorted(str(p.relative_to(www)) for p in www.rglob('*')
               if p.is_file() and p.name not in ('version.txt', 'files.txt'))
(www / 'files.txt').write_text('\n'.join(files) + '\n', encoding='utf-8')

vf = www / 'version.txt'
ver = int(vf.read_text().strip()) if vf.exists() else 0
if changed or not vf.exists():
    ver += 1
    vf.write_text(f'{ver}\n')
print('www version', ver, '(changed)' if changed else '(no change)')
