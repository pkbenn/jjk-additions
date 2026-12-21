"""
The balance model behind the numbers in Grades, CurseType, the spawn rules and the drop rates.

    python3 balance/model.py

It estimates how long each grade takes for an ordinary player. It's a model, not a measurement: the assumptions are
at the top so they're easy to change once there's real playtime to compare against.
"""

# ---------------------------------------------------------------- assumptions about play
HOSTILE_KILLS_PER_HOUR = 40       # an ordinary mix of building, exploring and fighting at night
SITE_CLEARS_PER_HOUR = {0: 0.3, 1: 0.4, 2: 0.4, 3: 0.35, 4: 0}   # shrines early, schools/wombs/sanctums later
SPECIAL_CURSES_PER_HOUR_AT_G1 = 0.35    # a natural Special Grade every ~3 hours once they can find you

# ---------------------------------------------------------------- the mod's numbers
XP_REQUIRED = [0, 120, 480, 1050, 2600]
NAMES = ["Grade 4", "Grade 3", "Grade 2", "Grade 1", "Special Grade"]
VANILLA_XP = 1   # most hostile mobs (max health / 20, 1..5)
VANILLA_WEIGHT_X_GROUP = 1000    # zombies, skeletons, spiders, creepers... (spawn weight x average group size)
# curse: (grade, xp, spawn weight, average group)
CURSES = {
    "fly_head": (0, 3, 30, 4.5), "gnawing_grub": (0, 4, 25, 3), "lurker": (1, 8, 25, 1.5), "weeping_doll": (1, 10, 14, 1.5),
    "hundred_eye": (1, 12, 14, 1), "glutton": (2, 20, 10, 1), "teke_teke": (2, 22, 7, 1), "rokurokubi": (2, 25, 7, 1),
    "kuchisake_onna": (3, 45, 4, 1), "tsuchigumo": (3, 50, 2, 1),
}
SPECIAL_XP = 220
SITE_XP = {0: 20, 1: 35, 2: 50, 3: 200}   # what a player at that grade is usually clearing (shrine; shrine/school; school; womb/sanctum)


def spawnable(curse_grade, player_grade):
    """Natural spawns: a curse only appears near a player at most one grade below it."""
    return curse_grade <= player_grade + 1


def xp_per_hour(g):
    pool = [(xp, w * grp) for (cg, xp, w, grp) in CURSES.values() if spawnable(cg, g)]
    curse_mobs = sum(n for _, n in pool)
    curse_share = curse_mobs / (curse_mobs + VANILLA_WEIGHT_X_GROUP)
    avg_curse_xp = sum(xp * n for xp, n in pool) / curse_mobs
    kills = HOSTILE_KILLS_PER_HOUR
    xp = kills * curse_share * avg_curse_xp + kills * (1 - curse_share) * VANILLA_XP
    xp += SITE_CLEARS_PER_HOUR[g] * SITE_XP.get(g, 0)
    if g >= 3:
        xp += SPECIAL_CURSES_PER_HOUR_AT_G1 * SPECIAL_XP
    return xp, curse_share, avg_curse_xp


if __name__ == "__main__":
    total = 0
    print(f"{'grade':<14}{'XP/hour':>9}{'curse share':>13}{'avg curse XP':>14}{'XP needed':>11}{'hours':>8}")
    for g in range(4):
        rate, share, avg = xp_per_hour(g)
        need = XP_REQUIRED[g + 1] - XP_REQUIRED[g]
        hours = need / rate
        total += hours
        print(f"{NAMES[g]:<14}{rate:>9.0f}{share:>13.0%}{avg:>14.1f}{need:>11}{hours:>8.1f}")
    print(f"{'to Special Grade':<46}{XP_REQUIRED[4]:>11}{total:>8.1f}")
