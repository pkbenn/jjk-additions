"""Damage audit of every technique, from the numbers in the source.   python3 balance/audit.py [--new]

For each move and grade it prints the damage of one cast against a mob (PvE multiplier included), how many casts kill a
same-grade curse, damage per 100 CE, damage per second of cooldown, and the share of a 20 HP player one cast takes
(no armour; PvP doesn't get the PvE multiplier). Single target; area moves hit everyone in the area for the same.
"""
import sys

NEW = "--new" in sys.argv
G = ["G4", "G3", "G2", "G1", "Sp"]
CURSE_HP = [8, 30, 75, 130, 520]           # typical same-grade curse (Special = the Disasters / Finger Bearer, 450-600)
MAX_CE = [100, 150, 200, 250, 300]
PVE = [1, 1.3, 1.9, 2.4, 3.5]
POWER = [0.7 + 0.2 * g for g in range(5)]
SWORD = 8                                   # a netherite sword; the cursed tools are 7-15


def fist_old(g):
    # weapon + bonus, then a delayed hit; the whole thing was a technique, so the PvE multiplier hit the weapon too
    return (SWORD + 4 + 2 * g) * PVE[g] + (3 + 1.5 * g) * PVE[g], (SWORD + 4 + 2 * g) + (3 + 1.5 * g)


def fist_new(g):
    # only the cursed energy is multiplied; the weapon hits for what it is
    return SWORD + (FIST_BONUS[0] + FIST_BONUS[1] * g) * PVE[g] + (FIST_DELAY[0] + FIST_DELAY[1] * g) * PVE[g], \
        SWORD + FIST_BONUS[0] + FIST_BONUS[1] * g + FIST_DELAY[0] + FIST_DELAY[1] * g


FIST_BONUS, FIST_DELAY = (2, 1), (1, 1)
PLAYER_HP = [20 + (7 if NEW else 2) * g for g in range(5)]  # max health gained per grade (fingers add more)

# name: (raw damage at grade g, CE, cooldown ticks, min grade, area?)
MOVES = {
    "Divergent Fist (sword)": (None, 15, 40 if NEW else 20, 0, False),
    "Blue (full duration)":   (lambda g: ((1 + 0.5 * g) if NEW else (2 + g)) * 6, 30, 160, 1, True),
    "Red":                    (lambda g: 8 + 3 * g, 45, 120, 2, True),
    "Hollow Purple (instant)": (lambda g: 40, 150, 600, 4, True),
    "Ice: Frost Calm":        (lambda g: 5 * POWER[g], 16, 50, 0, True),
    "Ice: Spikes":            (lambda g: 8 * POWER[g], 20, 70, 0, True),
    "Ice: Encase":            (lambda g: 4 * POWER[g], 30, 240, 3, False),
    "Flames: Ember Insects":  (lambda g: 3 * 4 * POWER[g], 14, 40, 0, False),
    "Flames: Eruption":       (lambda g: ((8 + 4 * 1) if NEW else (14 + 12)) * POWER[g], 22, 70, 0, True),
    "Flames: Flame Wave":     (lambda g: 7 * POWER[g], 22, 100, 0, True),
    "Flames: Meteor":         (lambda g: 32 * POWER[g], 80, 900, 4, True),
    "Blood: Piercing Blood":  (lambda g: 12 * POWER[g], 15, 60, 0, False),
    "Blood: Supernova":       (lambda g: 7 * POWER[g], 20, 120, 0, True),
    "Speech: Blast Away":     (lambda g: 3 * POWER[g], 12, 40, 0, True),
    "Speech: Plummet":        (lambda g: 4 * POWER[g], 18, 100, 2, False),
    "Speech: Crush":          (lambda g: 11 * POWER[g], 22, 120, 2, False),
    "Speech: Get Twisted":    (lambda g: 14 * POWER[g], 25, 140, 2, False),
    "Speech: Explode":        (lambda g: 8 * POWER[g], 35, 200, 3, False),
    "Speech: Die":            (lambda g: 24 * POWER[g], 60, 600, 4, False),
    "Projection: Frame Touch": (lambda g: 3 * POWER[g], 10, 60, 0, False),
    "Projection: dash x3":    (lambda g: ((3 + 4.5 + 6) if NEW else (4 + 6 + 8)) * POWER[g], 12 * 3, 30 * 3, 0, False),
    "Transfig: Soul Touch":   (lambda g: 6 + g, 12, 16, 0, False),
    "Transfig: Body Repel":   (lambda g: 8 * POWER[g], 25, 120, 0, True),
    "Hakari: Rough Energy":   (lambda g: 5 + g, 10, 12, 0, False),
    "Hakari: Shutter Slam":   (lambda g: 9 + 1.5 * g, 20, 100, 1, False),
    "Hakari: Ball Rush (5)":  (lambda g: 5 * ((1.8 + 0.35 * g) if NEW else (2.5 + 0.5 * g)), 18, 60, 0, False),
    "Puppet: Cannon":         (lambda g: (15 if NEW else 20) * POWER[g], 35, 160, 2, False),
    "Restriction: Leap Strike": (lambda g: 8 + 2 * g, 0, 160, 2, True),
    "Restriction: Flash Step": (lambda g: 4 + 2 * g, 0, 50, 0, False),
}


def row(name, g, raw):
    dmg_mob, dmg_pvp = raw
    _, ce, cd, mg, area = MOVES[name]
    casts = CURSE_HP[g] / dmg_mob
    per_ce = dmg_mob / ce * 100 if ce else float("inf")
    dps = dmg_mob / (cd / 20)
    return casts, per_ce, dps, dmg_pvp / PLAYER_HP[g]


if __name__ == "__main__":
    fist = fist_new if NEW else fist_old
    print(("NEW" if NEW else "CURRENT") + " numbers.  Each cell: casts to kill a same-grade curse | dmg per 100 CE | % of a same-grade player's health")
    print(f"{'move':<26}" + "".join(f"{g:>22}" for g in G))
    for name, (f, ce, cd, mg, area) in MOVES.items():
        cells = ""
        for g in range(5):
            if g < mg:
                cells += f"{'-':>22}"
                continue
            raw = fist(g) if f is None else (f(g) * PVE[g], f(g))
            casts, per_ce, dps, pvp = row(name, g, raw)
            ce_txt = f"{per_ce:4.0f}" if ce else " free"
            cells += f"{casts:6.1f} |{ce_txt} |{pvp * 100:4.0f}%"
        print(f"{name:<26}" + cells)


# ---------------------------------------------------------------- the other direction: curses vs players, and everything else
CURSES = {   # name: (grade 0-4, health, melee, [(ability, damage, bypasses armour?)])
    "Fly Head": (0, 6, 2, []), "Gnawing Grub": (0, 10, 3, [("emerge bite", 5, False)]),
    "Lurker": (1, 30, 6, []), "Weeping Doll": (1, 28, 5, []), "Hundred-Eye": (1, 34, 4, [("gaze beam", 5, True)]),
    "Glutton": (2, 80, 10, [("slam", 8, False)]), "Teke Teke": (2, 70, 9, [("dash", 8, False)]), "Rokurokubi": (2, 75, 9, []),
    "Kuchisake-onna": (3, 120, 14, []), "Tsuchigumo": (3, 140, 12, [("web", 3, False)]),
    "Finger Bearer": (4, 600, 18, [("beam", 14, True)]), "Cinder Disaster": (4, 525, 16, [("eruption", 12, False)]),
    "Grove Disaster": (4, 480, 12, [("roots", 8, False)]), "Tide Disaster": (4, 570, 15, [("wave", 8, False)]),
    "Flesh Disaster": (4, 450, 14, [("aura", 4, True)]), "Rika": (4, 900, 20, []), "Mahoraga": (4, 300, 16, [("slam", 14, False)]),
}


def curse_table():
    hp = PLAYER_HP
    print("\nCURSES vs a same-grade player (Normal difficulty, no armour): hits to kill;  and a same-grade sorcerer's main move: casts to kill it")
    print(f"{'curse':<18}{'grade':>6}{'hp':>6}{'melee':>7}{'hits to kill player':>21}{'its ability':>16}")
    for name, (g, h, melee, abil) in CURSES.items():
        ab = ", ".join(f"{a} {d}{'*' if b else ''}" for a, d, b in abil) or "-"
        print(f"{name:<18}{G[g]:>6}{h:>6}{melee:>7}{hp[g] / melee:>21.1f}{ab:>28}")
    print("  (* bypasses armour.  Hard difficulty multiplies mob melee by 1.5.)")


if __name__ == "__main__":
    curse_table()
