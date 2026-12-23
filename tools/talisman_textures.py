"""Summoning Talismans: a paper seal with each boss's own ink colour and mark."""
from PIL import Image, ImageColor

INK = {k: v for k, v in {'finger_bearer': '#9B1B30', 'cinder_disaster': '#FF8A20', 'grove_disaster': '#4E8A3A', 'tide_disaster': '#1FA89A', 'flesh_disaster': '#7FA8C8', 'rika': '#FF5FB4', 'sukuna': '#C8102E', 'kenjaku': '#6B2FA0',
                                   'nine_tailed_courtesan': '#2FA8A0', 'pox_mother': '#6E8A2A', 'gashadokuro': '#8A3A24', 'quake_catfish': '#5A4AA0',
                                   'cannoneer': '#2FB4D8', 'framebound_heir': '#B03A6A', 'quicksilver_alchemist': '#7A8894'}.items()}
# 6x8 marks, one per boss: finger, flame, leaf, wave, hand-stitched face, ring, four eyes, stitched brow
MARK = {
    "finger_bearer": ["..##..", "..##..", "..##..", ".###..", ".####.", ".####.", "..##..", "..##.."],
    "cinder_disaster": ["..#...", "..##..", ".###..", ".####.", "##.###", "##..##", "##..##", ".####."],
    "grove_disaster": ["....##", "..####", ".###.#", "###.##", "##.###", "#.###.", ".#....", "#....."],
    "tide_disaster": [".###..", "#...#.", "....#.", "..##..", "......", ".###..", "#...##", "......"],
    "flesh_disaster": ["#.##.#", "#....#", ".#..#.", "......", "#.##.#", "######", ".#..#.", "..##.."],
    "rika": ["..##..", ".####.", "..##..", ".####.", "##..##", "#....#", "##..##", ".####."],
    "sukuna": ["##..##", ".#..#.", "......", "##..##", ".#..#.", "......", "#.##.#", ".####."],
    "kenjaku": [".#..#.", "######", ".#..#.", "......", ".####.", "#.##.#", "##..##", ".####."],
    # JJK Additions Phase 7: a fan of tails, a coffin, a skull, a whiskered fish
    "nine_tailed_courtesan": ["#.##.#", "#.##.#", ".####.", "#.##.#", ".####.", "..##..", "..##..", ".####."],
    "pox_mother": ["..##..", ".####.", "######", "##..##", ".####.", ".####.", ".####.", "..##.."],
    "gashadokuro": [".####.", "######", "#.##.#", "#.##.#", "######", ".#..#.", ".####.", ".#.#.."],
    # 0.61: a barrel and its flash, a strip of film, a drop under a ring
    "cannoneer": ["#.##.#", ".####.", "#.##.#", "..##..", ".####.", ".#..#.", ".#..#.", ".####."],
    "framebound_heir": ["######", "#.##.#", "######", "##..##", "##..##", "######", "#.##.#", "######"],
    "quicksilver_alchemist": [".####.", "#....#", ".####.", "..##..", ".####.", "######", "######", ".####."],
    "quake_catfish": ["#....#", ".#..#.", ".####.", "#.##.#", "######", ".####.", "..##..", ".#..#."],
}


def lerp(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


for boss, ink in INK.items():
    img, ink = Image.new("RGBA", (16, 16)), ImageColor.getrgb(ink)
    for y in range(1, 16):
        for x in range(4, 12):
            if y == 15 and x % 3 == 1:
                continue   # torn bottom edge
            k = 0.78 if x in (4, 11) or y == 1 else 1.04 - (x - 4) * 0.02 - ((x * 7 + y * 5) % 5) * 0.012
            img.putpixel((x, y), lerp((238, 224, 188), k) + (255,))
    for x in range(5, 11):   # the ink band over the mark
        img.putpixel((x, 2), lerp(ink, 0.75) + (255,))
    for y, row in enumerate(MARK[boss]):
        for x, c in enumerate(row):
            if c == "#":
                img.putpixel((5 + x, 4 + y), lerp(ink, 1.1 - y * 0.05) + (255,))
    for x in (6, 7, 8, 9):
        img.putpixel((x, 13), lerp(ink, 0.7) + (255,))
    img.save(f"src/main/resources/assets/jjk/textures/item/talisman_{boss}.png")
