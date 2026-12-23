"""Is every curse a fair fight for the weakest player who can meet it?   python3 balance/fairness.py [md]
Curses only come for players at most one grade below them. For that player (no boons, no fingers, iron armour for plain
blows; techniques ignore armour) it lists the worst single hit on Normal and Hard as a share of full health, what is
left of it after the 60% a second cap, and how long one player needs to exorcise it with one basic technique and a sword."""
import sys
HP = [20 + 7 * g for g in range(5)]
CE, REGEN = [100, 150, 200, 250, 300], [3, 4.5, 6, 7.5, 9]
POWER, PVE = [0.7, 0.9, 1.1, 1.3, 1.5], [1, 1.3, 1.9, 2.4, 3.5]
CAP = 0.6
# name: (grade, health, plain blow x2, biggest technique x2 (ignores armour), its warning in ticks)
C = {
    "Fly Head": (0, 24, 4, 0, 0), "Gnawing Grub": (0, 40, 10, 0, 20), "Lurker": (1, 120, 12, 0, 0), "Weeping Doll": (1, 112, 10, 0, 0),
    "Hundred-Eye": (1, 136, 8, 10, 16), "Glutton": (2, 320, 20, 0, 15), "Teke Teke": (2, 280, 18, 0, 6), "Rokurokubi": (2, 300, 18, 0, 8),
    "Kuchisake-onna": (3, 480, 28, 0, 0), "Tsuchigumo": (3, 560, 24, 0, 10), "Finger Bearer": (4, 2400, 36, 28, 20), "Cinder Disaster": (4, 2100, 32, 0, 22),
    "Grove Disaster": (4, 1920, 24, 0, 14), "Tide Disaster": (4, 2280, 30, 0, 11), "Flesh Disaster": (4, 1800, 30, 8, 9), "Rika": (4, 3600, 40, 0, 10),
    "Kenjaku (hunts from Grade 2)": (3, 4200, 40, 0, 20), "Sukuna": (4, 5000, 40, 52, 30),
    "Nine-Tailed Courtesan": (4, 2000, 26, 18, 14), "Pox Mother": (4, 2100, 28, 24, 24), "Gashadokuro": (4, 2400, 34, 28, 26), "Quake Catfish": (4, 2200, 30, 26, 20),
    "Falling Daruma": (3, 500, 26, 26, 20), "Hollow Worm": (3, 560, 28, 18, 16), "Sky Ray": (2, 280, 18, 14, 14), "Roc-Winged Curse": (3, 480, 24, 10, 12),
    "Rainbow Serpent": (3, 560, 28, 12, 18), "Cloth Wraith": (2, 280, 18, 8, 14), "Pack Ox": (1, 130, 12, 14, 20), "Hasshaku-sama": (3, 520, 26, 16, 16),
    "Tenome": (2, 320, 20, 14, 10), "Kunekune": (3, 480, 24, 16, 12), "Okiku": (2, 280, 18, 28, 180), "Paper Lantern": (0, 32, 4, 4, 12),
    "Gaki": (1, 128, 10, 0, 8), "Nure-onna": (3, 560, 26, 10, 16), "Overtime Salaryman": (2, 300, 18, 10, 14),
    # 0.61. (The Alchemist's Perfect Sphere is left out: it kills by design, at a walk, see quicksilver_alchemist.sphere*)
    "Cannoneer": (4, 2200, 26, 26, 50), "Framebound Heir": (4, 2200, 28, 18, 14), "Quicksilver Alchemist": (4, 2300, 28, 20, 20),
}
# marked ground: radius a player has to leave, and the ticks they get
RINGS = {"Courtesan foxfire": (1.8, 17), "Courtesan tail sweep (step back)": (2.2, 14), "Pox Mother coffin": (2.4, 24), "Gashadokuro stomp": (4.5, 26),
         "Gashadokuro grab": (2.6, 24), "Gashadokuro bones": (1.8, 20), "Catfish breach": (3.2, 20), "Daruma drop": (3.0, 20), "Worm burst": (2.4, 16),
         "Cannoneer's locked line": (1.1, 12), "Cannoneer split beam": (1.7, 21), "Alchemist spike": (1.6, 17)}


def armour(d, a=15, t=0):   # full iron
    return d * (1 - min(20, max(a / 5, a - 4 * d / (t + 8))) / 25)


def kill_time(g, hp):
    hit, cost = 12 * POWER[g] * PVE[g], 15          # Blood Pierce, a basic technique; one cast a second at most
    melee = 7 * 1.0                                 # an iron-grade sword, one swing a second
    ce, t = CE[g], 0
    while hp > 0:
        t += 1
        ce = min(CE[g], ce + REGEN[g])
        if ce >= cost:
            ce -= cost
            hp -= hit
        hp -= melee
    return t


sep = " | "
print(sep.join(("Curse", "Weakest player it meets", "Health", "Worst hit, Normal", "Worst hit, Hard", "Hard, after the cap", "One player's kill time")))
print("---|---|---|---|---|---|---")
one = []
for n, (g, hp, blow, tech, warn) in C.items():
    p = max(0, g - 1)
    worst = [max(armour(blow * k), tech * k) / HP[p] for k in (1, 1.5)]
    if worst[1] >= 1:
        one.append(n)
    t = kill_time(p, hp)
    print(sep.join((n, "Grade " + str(4 - p), str(HP[p]), f"{worst[0]:.0%}", f"{worst[1]:.0%}", f"{min(CAP, worst[1]):.0%}", f"{t // 60}:{t % 60:02d}")))
print("\nWould kill a healthy player in one hit on Hard without the cap:", ", ".join(one) or "none")
bad = []
for n, (r, ticks) in RINGS.items():
    need = 0.25 + (r + 0.4) / 5.6                   # a quarter second to react, then sprint from the very middle
    ok = need * 20 <= ticks + 3                     # (3 ticks: a dodge covers the rest)
    print(f"{n}: {ticks / 20:.2f} s of warning, {need:.2f} s needed to run out {'ok' if ok else 'TOO SHORT'}")
    if not ok:
        bad.append(n)
assert not bad, bad
