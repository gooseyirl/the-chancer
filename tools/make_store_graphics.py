# Makes the Play Store graphics: the 512x512 icon and the 1024x500 feature
# graphic, as SVGs, then renders them to PNG with Playwright (Chromium).
# Usage: python3 tools/make_store_graphics.py android/play
# Reuses the icon drawing (colours, card, mask) from tools/make_icon.py.
import os
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
src = (ROOT / "tools/make_icon.py").read_text()
ns = {}
exec(src[: src.index("res=sys.argv[1]")], ns)  # only the shapes and colours
FELT_L, FELT, FELT_D = ns["FELT_L"], ns["FELT"], ns["FELT_D"]
IVORY, BRASS, BRASSD, RED = ns["IVORY"], ns["BRASS"], ns["BRASSD"], ns["RED"]
fg = ns["fg_svg"]()
FONTS = ROOT / "android/app/src/main/res/font"


def felt(id_, cx, cy, r):
    return (f'<radialGradient id="{id_}" cx="{cx}" cy="{cy}" r="{r}" gradientUnits="userSpaceOnUse">'
            f'<stop offset="0" stop-color="{FELT_L}"/><stop offset="0.6" stop-color="{FELT}"/>'
            f'<stop offset="1" stop-color="{FELT_D}"/></radialGradient>')


# Play masks the icon itself, so it's a full square with no rounding.
ICON = f'''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="18 18 72 72">
<defs>{felt("g", 54, 44, 70)}</defs>
<rect x="0" y="0" width="108" height="108" fill="url(#g)"/>{fg}</svg>'''

# Feature graphic: the icon's cards on the left, the name and tagline right.
FEATURE = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">
<defs>{felt("f", 400, 200, 700)}
<style>
@font-face {{ font-family: Playfair; src: url("{(FONTS / 'playfair_display.ttf').as_uri()}"); }}
@font-face {{ font-family: DMSans; src: url("{(FONTS / 'dm_sans.ttf').as_uri()}"); }}
</style></defs>
<rect width="1024" height="500" fill="url(#f)"/>
<rect x="18" y="18" width="988" height="464" rx="26" fill="none" stroke="{BRASS}" stroke-opacity="0.35" stroke-width="2"/>
<g transform="translate(70 40) scale(3.9) translate(-18 -18)">{fg}</g>
<text x="420" y="232" font-family="Playfair" font-weight="700" font-size="92" fill="{IVORY}">The Chancer</text>
<line x1="424" y1="268" x2="560" y2="268" stroke="{BRASS}" stroke-width="3"/>
<text x="424" y="322" font-family="DMSans" font-size="34" fill="{BRASS}">One word. One bluffer. Find them.</text>
</svg>'''


def main():
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    from playwright.sync_api import sync_playwright
    with sync_playwright() as p:
        # A pre-installed Chromium can be named with $CHROMIUM (e.g. /opt/pw-browsers/chromium).
        browser = p.chromium.launch(executable_path=os.environ.get("CHROMIUM") or None)
        for name, svg, (w, h) in (("ic_launcher_512", ICON, (512, 512)), ("feature_graphic", FEATURE, (1024, 500))):
            page = browser.new_page(viewport={"width": w, "height": h}, device_scale_factor=1)
            tmp = out / f".{name}.svg"
            tmp.write_text(svg)
            page.goto(tmp.resolve().as_uri())
            page.wait_for_timeout(300)
            page.screenshot(path=str(out / f"{name}.png"), omit_background=False)
            tmp.unlink()
            page.close()
        browser.close()
    print("Wrote", out / "ic_launcher_512.png", "and", out / "feature_graphic.png")


if __name__ == "__main__":
    main()
