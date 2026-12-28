"""Draws the iOS app icon (1024x1024, square, no transparency: iOS rounds the
corners itself) from the same art as the Android launcher icon.

Usage: python3 tools/make_ios_icon.py ios/TheChancer/Assets.xcassets
Needs Node with Playwright (to render the SVG to PNG).
"""
import os, subprocess, sys, tempfile

here = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(here, "make_icon.py")).read()
# Only the drawing functions: the Android script writes files when run.
ns = {}
exec(compile(src.split("res=sys.argv[1]")[0], "make_icon.py", "exec"), ns)

# The adaptive icon's 72/108 safe area, filling the square.
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="18 18 72 72">
<defs><radialGradient id="g" cx="54" cy="44" r="70" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="{ns["FELT_L"]}"/><stop offset="0.6" stop-color="{ns["FELT"]}"/><stop offset="1" stop-color="{ns["FELT_D"]}"/></radialGradient></defs>
<rect x="0" y="0" width="108" height="108" fill="url(#g)"/>
{ns["fg_svg"]()}</svg>'''

out = os.path.abspath(os.path.join(sys.argv[1], "AppIcon.appiconset", "AppIcon-1024.png"))
with tempfile.TemporaryDirectory() as tmp:
    path = os.path.join(tmp, "icon.svg")
    open(path, "w").write(svg)
    js = f"""
const {{ chromium }} = require('playwright');
(async () => {{
  const b = await chromium.launch();
  const p = await b.newPage({{ viewport: {{ width: 1024, height: 1024 }} }});
  await p.goto('file://{path}');
  await p.screenshot({{ path: '{out}', omitBackground: false }});
  await b.close();
}})();
"""
    subprocess.run(["node", "-e", js], check=True, cwd=tmp)
print("wrote", out)
