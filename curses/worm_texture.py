"""Texture for the Inventory Curse coiled around its wearer (client/last/WormLayer): 64x64, four regions.
  skin (0,0)-(32,32): mauve, ringed and wrinkled    belly (32,0)-(64,32): paler, softer rings
  maw (0,32)-(32,64): wet dark red, ridged throat   tooth (32,32)-(48,48)   eye (48,32)-(64,48)"""
import os
import numpy as np
from PIL import Image
from curselib import smooth_noise

OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/jjk/textures/entity/inventory_worm.png")
rng = np.random.default_rng(7)
img = np.zeros((64, 64, 4), np.float32)


def region(x0, y0, w, h, base, alt, rings, ring_dark, mottle):
    n = smooth_noise(w, h, 3.0, rng)
    m = smooth_noise(w, h, 6.0, rng)
    col = np.array(base, np.float32)[None, None, :] * (0.9 + 0.2 * n[..., None])
    k = np.clip((m - 0.55) / 0.45, 0, 1)[..., None] * mottle
    col = col * (1 - k) + np.array(alt, np.float32) * k
    if rings:
        for y in range(0, h, rings):
            col[y, :] *= ring_dark
            if y + 1 < h: col[y + 1, :] *= (1 + ring_dark) / 2 + 0.25
    img[y0:y0 + h, x0:x0 + w, :3] = col
    img[y0:y0 + h, x0:x0 + w, 3] = 255


region(0, 0, 32, 32, (178, 146, 170), (128, 92, 124), 4, 0.72, 0.35)      # skin
region(32, 0, 32, 32, (214, 186, 190), (180, 150, 158), 6, 0.86, 0.2)     # belly
region(0, 32, 32, 32, (86, 16, 30), (40, 4, 12), 5, 0.6, 0.5)             # maw
region(32, 32, 16, 16, (238, 230, 208), (200, 190, 164), 0, 1, 0.2)       # tooth
region(48, 32, 16, 16, (210, 30, 34), (140, 10, 16), 0, 1, 0.1)           # eye
yy, xx = np.mgrid[0:16, 0:16]
pupil = (xx - 7.5) ** 2 + (yy - 7.5) ** 2 < 9
img[32:48, 48:64, :3][pupil] = (20, 4, 6)
glint = (xx - 5.5) ** 2 + (yy - 5.5) ** 2 < 2
img[32:48, 48:64, :3][glint] = (255, 220, 220)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA").save(OUT)
print("wrote", OUT)
