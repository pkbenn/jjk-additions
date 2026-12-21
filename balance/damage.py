"""How many hits/casts it takes to kill a same-grade curse.  python3 balance/damage.py"""
G = ["G4", "G3", "G2", "G1", "Sp"]
CURSE_HP = [8, 30, 75, 130, 600]        # typical same-grade curse (Special = Finger Bearer)
MAX_CE = [100, 150, 200, 250, 300]
POWER = [0.7, 0.9, 1.1, 1.3, 1.5]        # existing flat-technique scaling
import sys
PVE = [float(x) for x in sys.argv[1].split(",")] if len(sys.argv) > 1 else [1, 1, 1, 1, 1]
# name: (damage(g), CE cost, min grade)
moves = {
    "Ice Spikes":      (lambda g: 8 * POWER[g], 20, 0),
    "Flame Eruption":  (lambda g: (14 + 12) * POWER[g], 22, 0),
    "Blood Pierce":    (lambda g: 12 * POWER[g], 15, 0),
    "Soul Touch":      (lambda g: 6 + g, 12, 0),
    "Speech Twisted":  (lambda g: 14 * POWER[g], 25, 2),
    "Red (good QTE)":  (lambda g: 8 + 3 * g, 45, 2),
    "Rough Energy":    (lambda g: 5 + g, 10, 0),
    "Shutter Slam":    (lambda g: 9 + 1.5 * g, 20, 1),
    "Ball Rush (5 hit)": (lambda g: 5 * (2.5 + 0.5 * g), 18, 0),
    "Divergent Fist":  (lambda g: 1 + 0.5 * g + 4 + 2 * g + 3 + 1.5 * g, 15, 0),
    "Meteor":          (lambda g: 32 * POWER[g], 80, 4),
}
print("casts to kill a same-grade curse (CE bars needed)   PvE x", PVE)
print(f"{'move':<18}" + "".join(f"{g:>13}" for g in G))
for name, (dmg, ce, mg) in moves.items():
    row = ""
    for g in range(5):
        if g < mg: row += f"{'-':>13}"; continue
        n = CURSE_HP[g] / (dmg(g) * (PVE[g] if name != "Divergent Fist" else 1))
        row += f"{n:>7.1f} ({n * ce / MAX_CE[g]:.1f})"
    print(f"{name:<18}" + row)
