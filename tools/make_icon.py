# Makes the launcher icon: vector drawables in <res>/drawable, plus SVGs of the
# legacy (pre-Android 8) icons in /tmp/icon to render to PNG.
# Usage: python3 tools/make_icon.py android/app/src/main/res
import os,sys
MASK="M2,9C2,6.5 5,6 8,6.5C10,7 11,8 12,8C13,8 14,7 16,6.5C19,6 22,6.5 22,9C22,13 20,16 17,16C14.5,16 13.5,14 12,14C10.5,14 9.5,16 7,16C4,16 2,13 2,9ZM5.2,10.6a2.3,1.5 0,1 0,4.6 0a2.3,1.5 0,1 0,-4.6 0ZM14.2,10.6a2.3,1.5 0,1 0,4.6 0a2.3,1.5 0,1 0,-4.6 0Z"
CARD="M40,31h28a4,4 0,0 1,4 4v38a4,4 0,0 1,-4 4h-28a4,4 0,0 1,-4 -4v-38a4,4 0,0 1,4 -4z"   # 36x46 centred at 54,54
INNER="M41.5,34h25a2,2 0,0 1,2 2v36a2,2 0,0 1,-2 2h-25a2,2 0,0 1,-2 -2v-36a2,2 0,0 1,2 -2z"
def diamond(cx,cy,r): return f"M{cx},{cy-r}L{cx+r*0.72},{cy}L{cx},{cy+r}L{cx-r*0.72},{cy}Z"
PIPS=diamond(44.5,40,3.2)+diamond(63.5,68,3.2)
S=1.3; TX=54-12*S; TY=54-11*S
FELT_L,FELT,FELT_D="#1F5A45","#123A2D","#0A2219"; IVORY="#F1E9D6"; BRASS="#D4B06A"; BRASSD="#B08D4A"; RED="#D9534F"
def svg(size, round_=False):
    clip = f'<clipPath id="c"><circle cx="54" cy="54" r="54"/></clipPath>' if round_ else f'<clipPath id="c"><rect x="0" y="0" width="108" height="108" rx="20"/></clipPath>'
    # legacy icons: show the adaptive 72/108 inner area
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="18 18 72 72">
<defs><radialGradient id="g" cx="54" cy="44" r="70" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="{FELT_L}"/><stop offset="0.6" stop-color="{FELT}"/><stop offset="1" stop-color="{FELT_D}"/></radialGradient>
{clip.replace('cx="54" cy="54" r="54"','cx="54" cy="54" r="36"').replace('x="0" y="0" width="108" height="108" rx="20"','x="18" y="18" width="72" height="72" rx="13"')}</defs>
<g clip-path="url(#c)"><rect x="0" y="0" width="108" height="108" fill="url(#g)"/>
{fg_svg()}</g></svg>'''
def fg_svg():
    return f'''<g transform="rotate(12 54 54)"><path d="{CARD}" fill="{BRASSD}"/></g>
<g transform="rotate(-6 54 54)"><path d="{CARD}" fill="{IVORY}"/><path d="{INNER}" fill="none" stroke="{BRASS}" stroke-width="1"/>
<path d="{PIPS}" fill="{RED}"/>
<g transform="translate({TX} {TY}) scale({S})"><path d="{MASK}" fill="{FELT}" fill-rule="evenodd"/></g></g>'''
res=sys.argv[1]
open(f"{res}/drawable/ic_launcher_background.xml","w").write(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <!-- Green card-table felt, lighter in the middle. Made by tools/make_icon.py -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="radial" android:centerX="54" android:centerY="44"
                android:gradientRadius="70">
                <item android:offset="0" android:color="#FF{FELT_L[1:]}" />
                <item android:offset="0.6" android:color="#FF{FELT[1:]}" />
                <item android:offset="1" android:color="#FF{FELT_D[1:]}" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
''')
open(f"{res}/drawable/ic_launcher_foreground.xml","w").write(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <!-- A brass card behind an ivory one with red pips and the Chancer's mask. Made by tools/make_icon.py -->
    <group android:rotation="12" android:pivotX="54" android:pivotY="54">
        <path android:fillColor="#FF{BRASSD[1:]}" android:pathData="{CARD}" />
    </group>
    <group android:rotation="-6" android:pivotX="54" android:pivotY="54">
        <path android:fillColor="#FF{IVORY[1:]}" android:pathData="{CARD}" />
        <path android:strokeColor="#FF{BRASS[1:]}" android:strokeWidth="1" android:pathData="{INNER}" />
        <path android:fillColor="#FF{RED[1:]}" android:pathData="{PIPS}" />
        <group android:translateX="{TX:.2f}" android:translateY="{TY:.2f}" android:scaleX="{S}" android:scaleY="{S}">
            <path android:fillColor="#FF{FELT[1:]}" android:fillType="evenOdd" android:pathData="{MASK}" />
        </group>
    </group>
</vector>
''')
M=2.2; open(f"{res}/drawable/ic_launcher_monochrome.xml","w").write(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <!-- Themed icon: the mask alone. Made by tools/make_icon.py -->
    <group android:translateX="{54-12*M:.2f}" android:translateY="{54-11*M:.2f}" android:scaleX="{M}" android:scaleY="{M}">
        <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{MASK}" />
    </group>
</vector>
''')
for d,px in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    open(f"/tmp/icon/{d}.svg","w").write(svg(px)); open(f"/tmp/icon/{d}_round.svg","w").write(svg(px,True))
open("/tmp/icon/big.svg","w").write(svg(512)); open("/tmp/icon/big_round.svg","w").write(svg(512,True))
