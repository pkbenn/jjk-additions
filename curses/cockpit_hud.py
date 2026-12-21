"""The mech's first-person cockpit frame: canopy struts, the top rail, the dashboard, glass tint. The live readouts are
drawn over it in code (client/puppet/CockpitHud.java), into the panels laid out here.
Run: python3 cockpit_hud.py -> assets/jjk/textures/gui/mech_cockpit.png (and /tmp/cockpit_preview.png)."""
import os, random
from PIL import Image, ImageDraw, ImageFilter

W, H = 1280, 720
OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk/textures/gui/mech_cockpit.png")
random.seed(5)

FRAME = (34, 38, 48, 255)
FRAME_HI = (62, 70, 86, 255)
FRAME_LO = (20, 22, 28, 255)
PANEL = (16, 20, 30, 236)
WHITE = (205, 210, 218, 255)
RED = (190, 40, 44, 255)
GLOW = (110, 190, 255, 255)

# layout, as fractions of the screen (CockpitHud.java uses the same numbers)
DASH_TOP, DASH_MID = 0.80, 0.885        # dashboard top at the sides, and in the middle (lower: keeps the view ahead clear)
LEFT_PANEL = (0.035, 0.83, 0.30, 0.975)
RIGHT_PANEL = (0.70, 0.83, 0.965, 0.975)
TOP_RAIL = 0.055
COMPASS = (0.36, 0.0, 0.64, 0.085)


def P(x, y):
    return (round(x * W), round(y * H))


img = Image.new("RGBA", (W, H), (0, 0, 0, 0))

# glass: a faint blue tint thickening towards the edges, a few long scratches
tint = Image.new("RGBA", (W, H), (0, 0, 0, 0))
td = ImageDraw.Draw(tint)
for i in range(40):
    a = int(1.4 * (40 - i))
    td.rectangle([i * 8, i * 5, W - i * 8, H - i * 5], outline=(90, 150, 220, max(0, a // 3)), width=8)
img = Image.alpha_composite(img, tint.filter(ImageFilter.GaussianBlur(18)))
d = ImageDraw.Draw(img)
for _ in range(7):
    x0, y0 = random.randint(100, W - 100), random.randint(80, int(H * 0.7))
    L = random.randint(40, 140)
    d.line([x0, y0, x0 + L, y0 + random.randint(-12, 12)], fill=(220, 235, 255, 26), width=1)

# side struts: from the top corners down to the dashboard, narrowing
for side in (0, 1):
    pts = [(0.0, 0.0), (0.11, 0.0), (0.035, DASH_TOP), (0.0, DASH_TOP)]
    if side:
        pts = [(1 - x, y) for x, y in pts]
    d.polygon([P(*p) for p in pts], fill=FRAME)
    inner = [pts[1], pts[2]]
    d.line([P(*inner[0]), P(*inner[1])], fill=FRAME_HI, width=6)
    d.line([P(inner[0][0] + (-0.006 if side == 0 else 0.006), inner[0][1]), P(inner[1][0] + (-0.004 if side == 0 else 0.004), inner[1][1])], fill=GLOW, width=2)
    for k in range(5):   # rivets down the strut
        t = 0.12 + k * 0.17
        x = (pts[1][0] + (pts[2][0] - pts[1][0]) * t) + (-0.025 if side == 0 else 0.025)
        y = DASH_TOP * t
        cx, cy = P(x, y)
        d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill=FRAME_HI, outline=FRAME_LO)
    sx = 0.018 if side == 0 else 0.982   # a red-and-white stripe on the strut
    d.line([P(sx, 0.18), P(sx, 0.42)], fill=RED, width=7)
    d.line([P(sx, 0.43), P(sx, 0.50)], fill=WHITE, width=7)

# the top rail, with a raised housing in the middle for the compass
d.polygon([P(0, 0), P(1, 0), P(1, TOP_RAIL), P(0, TOP_RAIL)], fill=FRAME)
cx0, cy0, cx1, cy1 = COMPASS
d.polygon([P(cx0 - 0.03, 0), P(cx1 + 0.03, 0), P(cx1, cy1), P(cx0, cy1)], fill=FRAME)
d.rectangle([P(cx0 + 0.01, 0.012), P(cx1 - 0.01, cy1 - 0.014)], fill=PANEL)
d.line([P(0.11, TOP_RAIL), P(cx0 - 0.002, TOP_RAIL)], fill=FRAME_HI, width=4)
d.line([P(cx1 + 0.002, TOP_RAIL), P(0.89, TOP_RAIL)], fill=FRAME_HI, width=4)
d.line([P(cx0, cy1), P(cx1, cy1)], fill=GLOW, width=2)

# the dashboard: high at the sides, dipping in the middle so the ground ahead stays in view
dash = [P(0, DASH_TOP), P(0.33, DASH_TOP), P(0.39, DASH_MID), P(0.61, DASH_MID), P(0.67, DASH_TOP), P(1, DASH_TOP), P(1, 1), P(0, 1)]
d.polygon(dash, fill=FRAME)
d.line(dash[:6], fill=FRAME_HI, width=5)
d.line([P(0, DASH_TOP + 0.008), P(0.33, DASH_TOP + 0.008), P(0.39, DASH_MID + 0.008), P(0.61, DASH_MID + 0.008), P(0.67, DASH_TOP + 0.008), P(1, DASH_TOP + 0.008)], fill=GLOW, width=2)
for (x0, y0, x1, y1) in (LEFT_PANEL, RIGHT_PANEL):   # the two readout screens
    d.rectangle([P(x0, y0), P(x1, y1)], fill=PANEL, outline=FRAME_LO, width=3)
    d.rectangle([P(x0, y0), P(x1, y0 + 0.004)], fill=(60, 110, 170, 200))
# the centre console under the dip: a small strip of lights
for k in range(9):
    x = 0.42 + k * 0.02
    c = RED if k in (0, 8) else (40, 70, 110, 255)
    d.rectangle([P(x, DASH_MID + 0.04), P(x + 0.012, DASH_MID + 0.055)], fill=c)
d.line([P(0.39, 0.975), P(0.61, 0.975)], fill=RED, width=5)
# panel lines and rivets across the dash
for x in (0.32, 0.68):
    d.line([P(x, DASH_TOP + 0.02), P(x, 1)], fill=FRAME_LO, width=3)
for k in range(14):
    cx, cy = P(0.01 + k * 0.0705, 0.993)
    d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=FRAME_HI)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
bg = Image.new("RGBA", (W, H), (120, 170, 220, 255))
ImageDraw.Draw(bg).rectangle([0, int(H * 0.55), W, H], fill=(80, 120, 60, 255))
Image.alpha_composite(bg, img).save("/tmp/cockpit_preview.png")
print("ok", OUT)
