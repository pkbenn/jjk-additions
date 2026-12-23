"""
Every sound effect in the mod, as a recipe built from synth.py. Run build.py to render them all to .ogg.

Each entry: name -> (folder, variants, subtitle, recipe). A recipe takes a variant index and returns audio.
"""
import numpy as np
from synth import *

S = {}


def sound(name, folder, subtitle, variants=1):
    def deco(fn):
        S[name] = (folder, variants, subtitle, fn)
        return fn
    return deco


def rnd(a, b):
    from synth import rng
    return rng.uniform(a, b)


# ============================================================== Gojo's techniques

@sound("level_up", "gojo", "Grade up")
def _(v):
    notes = [523.25, 659.25, 783.99, 1046.5]
    parts = [(bell(1.6, f, 0.5) * 0.5, i * 0.09) for i, f in enumerate(notes)]
    sparkle = grains(1.2, 40, lambda: partials(0.15, [rnd(3000, 7000)], [0.05]) * 0.25)
    return reverb(mix(*parts, (sparkle, 0.25, 0.6)), 1.6, 0.5, 0.3, 7000)


@sound("six_eyes", "gojo", "Six Eyes awaken")
def _(v):
    d = 2.8
    shimmer = np.zeros(n(d))
    for k in range(18):
        f = rnd(1200, 6000)
        shimmer += osc(f * curve(d, (0, 0.92), (d, 1.04)), d) * rnd(0.2, 1)
    shimmer *= curve(d, (0, 0), (1.4, 1), (d, 0))
    sub = thump(1.5, 90, 35, 0.2, 0.6, 0.1)
    rise = whoosh(2.0, 300, 6000, 2.0, 0.85, "pink", 0.3)
    return reverb(mix((shimmer, 0, 0.18), (sub, 0, 1.0), (rise, 0, 0.35)), 2.4, 0.9, 0.4, 8000)


@sound("finger_eat", "gojo", "Finger devoured")
def _(v):
    crunch = grains(0.35, 60, lambda: lp(noise(0.03), rnd(800, 2500)) * env(0.03, 0.001, 0.01), None)
    wet = sweep(noise(0.4, "pink"), (300, 1200), 3) * env(0.4, 0.01, 0.12)
    d = 2.0
    growl = formant(osc(curve(d, (0, 48), (d, 38)), d, "saw") + 0.3 * noise(d), ["u", "o", "ah"]) * curve(d, (0, 0), (0.6, 1), (d, 0))
    return reverb(mix((crunch, 0, 1.0), (wet, 0.05, 0.6), (drive(growl, 3) * 0.7, 0.3)), 1.8, 0.7, 0.3, 3000)


@sound("takeover", "gojo", "Something takes over")
def _(v):
    d = 3.0
    f = curve(d, (0, 40), (1.2, 55), (d, 48))
    src = osc(f, d, "saw") + osc(f * 1.01, d, "saw") + 0.4 * noise(d, "pink")
    roar = formant(src, ["u", "o", "a", "ah", "o"], q=5) * curve(d, (0, 0), (0.8, 1), (2.2, 0.8), (d, 0))
    swell = reverse(boom(1.2, 400, 0.4, 40, 0.5, 1.5))
    return reverb(mix((drive(roar, 4), 0.6, 0.8), (swell, 0, 0.6)), 2.0, 0.8, 0.35, 2500)


@sound("dismantle", "gojo", "Dismantle", 2)
def _(v):
    parts = []
    for k in range(6):
        sl = whoosh(0.12, rnd(2500, 4000), rnd(7000, 11000), 3, 0.4, "white", 0.2)
        ting = lp(metal(0.25, rnd(2200, 3400), 0.06, 0.8), 9000) * 0.25
        parts.append((add(sl, ting), k * rnd(0.05, 0.11), rnd(0.6, 1)))
    return reverb(mix(*parts), 0.8, 0.25, 0.2, 6000)


@sound("fist_charge", "gojo", "Cursed energy gathers")
def _(v):
    d = 0.9
    whine = osc(curve(d, (0, 280), (d, 950), kind="exp"), d) * 0.3 + osc(curve(d, (0, 420), (d, 1425), kind="exp"), d) * 0.15
    trem = 0.7 + 0.3 * osc(curve(d, (0, 8), (d, 22)), d)
    air = sweep(noise(d, "pink"), (200, 3000), 2.5)
    a = curve(d, (0, 0), (d * 0.9, 1), (d, 0.6))
    return (whine * trem + air * 0.8) * a


@sound("divergent_hit", "gojo", "Divergent Fist", 2)
def _(v):
    body = thump(0.5, rnd(150, 170), 45, 0.05, 0.12, 0.6)
    crack = hp(noise(0.08), 1200) * env(0.08, 0.0005, 0.02)
    smack = bp(noise(0.15, "pink"), 300, 2000) * env(0.15, 0.001, 0.04)
    return drive(mix((body, 0), (crack, 0, 0.6), (smack, 0, 0.7)), 1.5)


@sound("delayed_hit", "gojo", "Delayed impact")
def _(v):
    pre = reverse(bp(noise(0.25, "pink"), 200, 2500) * env(0.25, 0.001, 0.08)) * 0.7
    hit = thump(0.6, 120, 35, 0.07, 0.22, 0.4)
    ring = metal(0.8, 220, 0.25, 0.5) * 0.25
    return reverb(drive(mix((pre, 0), (hit, 0.24), (ring, 0.24)), 1.6), 0.9, 0.3, 0.2, 3000)


@sound("black_flash", "gojo", "Black Flash")
def _(v):
    d = 1.6
    zap = gate(hp(noise(0.5), 2500), 90, 0.55) * env(0.5, 0.001, 0.12)
    snap = hp(noise(0.03), 4000) * env(0.03, 0.0002, 0.006) * 2
    chirps = mix(*[(osc(curve(0.05, (0, rnd(3000, 6000)), (0.05, rnd(400, 900)), kind="exp"), 0.05) * env(0.05, 0.0005, 0.015), rnd(0, 0.4), 0.4) for _ in range(10)])
    impact = boom(1.4, 900, 0.35, 55, 1.0, 3.0)
    tail = crackle(1.2, 50, 2000, 9000) * curve(1.2, (0, 1), (1.2, 0)) * 0.5
    return reverb(mix((snap, 0), (zap, 0, 0.7), (chirps, 0.01), (impact, 0.015, 1.0), (tail, 0.15)), 1.4, 0.45, 0.25, 5000)


@sound("blue_cast", "gojo", "Blue")
def _(v):
    d = 1.2
    suck = sweep(noise(d, "pink"), (5000, 250), 2.2) * curve(d, (0, 0), (0.85, 1), (0.9, 0.3), (d, 0)) * 2
    thoom = thump(0.8, 90, 40, 0.15, 0.35, 0.05)
    hum = osc(curve(d, (0, 300), (0.9, 90), kind="exp"), d) * curve(d, (0, 0), (0.85, 0.5), (d, 0))
    return reverb(mix((suck, 0), (hum, 0, 0.5), (thoom, 0.85, 1.0)), 1.2, 0.4, 0.25, 4000)


@sound("blue_loop", "gojo", "Blue pulls")
def _(v):
    d = 0.8
    lfo = 600 + 400 * osc(5.5, d)
    vortex = sweep(noise(d, "pink"), lfo, 3) * 1.5
    low = osc(70 + 6 * osc(3, d), d) * 0.5
    return (vortex + low) * curve(d, (0, 0), (0.15, 1), (0.6, 1), (d, 0))


@sound("red_blast", "gojo", "Red")
def _(v):
    pop = hp(noise(0.02), 2000) * env(0.02, 0.0002, 0.004) * 1.5
    push = sweep(noise(0.9, "pink"), (250, 4500), 1.8) * env(0.9, 0.003, 0.22) * 2
    b = boom(1.3, 700, 0.35, 60, 0.9, 2.5)
    return reverb(mix((pop, 0), (b, 0.005), (push, 0.01, 0.7)), 1.2, 0.4, 0.2, 4500)


@sound("purple_stage1", "gojo", "Blue answers")
def _(v):
    d = 0.9
    tone = osc(curve(d, (0, 440), (d, 660), kind="exp"), d) + 0.4 * osc(curve(d, (0, 880), (d, 1320), kind="exp"), d)
    return reverb(add(tone * curve(d, (0, 0), (0.15, 1), (d, 0)) * 0.5, bell(0.8, 1320, 0.25) * 0.25), 1.0, 0.4, 0.3, 8000)


@sound("purple_stage2", "gojo", "Red answers")
def _(v):
    d = 0.9
    f = curve(d, (0, 330), (d, 495), kind="exp")
    tone = drive(osc(f, d, "saw") * 0.6 + osc(f * 0.5, d) * 0.6, 2.5)
    return reverb(lp(tone, 3000) * curve(d, (0, 0), (0.12, 1), (d, 0)) * 0.6, 1.0, 0.4, 0.3, 5000)


@sound("purple_ready", "gojo", "Hollow Purple ready")
def _(v):
    d = 1.6
    chord = sum(osc(f * curve(d, (0, 0.98), (d, 1.0)), d) * a for f, a in [(220, 1), (330, 0.7), (440, 0.6), (554, 0.4), (660, 0.3)])
    shimmer = sum(osc(rnd(2000, 5000), d) * rnd(0.05, 0.12) for _ in range(10))
    a = curve(d, (0, 0), (1.0, 1), (d, 0))
    return reverb(add((chord * 0.35 + shimmer) * a, thump(0.8, 110, 40, 0.1, 0.4, 0) * 0.6), 2.0, 0.8, 0.35, 7000)


@sound("purple_loop", "gojo", "Hollow Purple charges")
def _(v):
    d = 0.8
    hum = osc(110, d) + osc(111.6, d) + 0.5 * osc(220.5, d) + 0.25 * osc(331, d, "tri")
    return hum * curve(d, (0, 0), (0.2, 1), (0.6, 1), (d, 0)) * 0.4


@sound("purple_launch", "gojo", "Hollow Purple")
def _(v):
    d = 3.2
    swell = reverse(sweep(noise(1.2, "pink"), (200, 6000), 1.5) * env(1.2, 0.001, 0.4)) * 1.5
    b = boom(2.8, 500, 0.9, 38, 1.2, 3.0)
    tear = sweep(noise(2.0), (6000, 300), 2.0) * env(2.0, 0.01, 0.6) * 0.8
    chord = (osc(55, 2.5) + osc(82.5, 2.5) + osc(110, 2.5)) * env(2.5, 0.01, 0.9) * 0.3
    return reverb(mix((swell, 0), (b, 1.15), (tear, 1.15), (chord, 1.15)), 2.6, 1.1, 0.35, 3000)


@sound("purple_impact", "gojo", "Hollow Purple erases")
def _(v):
    b = boom(2.4, 450, 0.8, 35, 1.2, 3.5)
    crumble = grains(2.0, 70, lambda: lp(noise(0.05), rnd(400, 1800)) * env(0.05, 0.001, 0.015) * rnd(0.2, 0.8))
    return reverb(mix((b, 0), (crumble * curve(2.0, (0, 1), (2.0, 0)), 0.1, 0.6)), 2.4, 1.0, 0.35, 2500)


@sound("purple_collapse", "gojo", "Hollow Purple collapses")
def _(v):
    unstable = gate(sweep(noise(0.6, "pink"), (2000, 400), 2), 40, 0.6) * 1.5
    warble = osc(curve(0.6, (0, 600), (0.6, 120), kind="exp") * (1 + 0.1 * osc(23, 0.6)), 0.6) * env(0.6, 0.01, 0.3) * 0.5
    pop = boom(1.0, 1200, 0.25, 70, 0.6, 2.5)
    return reverb(mix((unstable, 0), (warble, 0), (pop, 0.45)), 1.0, 0.35, 0.2, 4000)


@sound("fizzle", "gojo", "Technique fizzles")
def _(v):
    hiss = hp(noise(0.7), 3000) * env(0.7, 0.005, 0.2) * 0.5
    pew = osc(curve(0.5, (0, 620), (0.5, 140), kind="exp"), 0.5) * env(0.5, 0.005, 0.18) * 0.6
    return hiss + mix((pew, 0), dur=0.7)


# ============================================================== Heavenly Restriction

def heartbeat(gap=0.18, f=55, amp=1.0):
    a = thump(0.35, f * 1.6, f * 0.8, 0.04, 0.09, 0.05)
    b = thump(0.35, f * 1.4, f * 0.75, 0.04, 0.08, 0.03) * 0.7
    return mix((a, 0), (b, gap)) * amp


@sound("restriction_grant", "heavenly", "Heavenly Restriction binds")
def _(v):
    d = 2.4
    drone = lp(osc(41, d, "saw") + osc(41.5, d, "saw"), 300) * curve(d, (0, 0), (1.2, 1), (d, 0)) * 0.4
    beats = mix((heartbeat(), 0.1), (heartbeat(), 0.9), (heartbeat(0.17, 52, 1.2), 1.6))
    return reverb(drone + mix((beats, 0), dur=d), 1.5, 0.6, 0.3, 2000)


@sound("crush_charge", "heavenly", "Muscles tense")
def _(v):
    d = 1.2
    t = tt(d)
    creak = np.zeros(n(d))
    rate = curve(d, (0, 18), (d, 70))
    ph = np.cumsum(rate) / SR
    pulses = (np.diff(np.floor(ph), prepend=0) > 0).astype(float)
    creak = sweep(pulses, curve(d, (0, 400), (d, 900)), 6) * 3
    rumble = lp(noise(d, "brown"), 120) * curve(d, (0, 0), (d, 1)) * 0.8
    return drive(creak * curve(d, (0, 0.3), (d, 1)) + rumble, 1.5)


@sound("leap_launch", "heavenly", "Leap")
def _(v):
    push = thump(0.4, 110, 45, 0.05, 0.12, 0.3)
    dirt = lp(noise(0.25, "pink"), 1500) * env(0.25, 0.002, 0.06) * 0.6
    up = whoosh(0.8, 300, 2500, 1.5, 0.35, "pink", 0.25)
    return mix((push, 0), (dirt, 0), (up, 0.03, 0.8))


@sound("unshackled", "heavenly", "Unshackled")
def _(v):
    d = 2.0
    f = curve(d, (0, 70), (0.5, 95), (d, 80))
    roar = formant(osc(f, d, "saw") + osc(f * 1.5, d, "saw") * 0.4 + noise(d, "pink") * 0.5, ["o", "a", "ah", "a"], q=4)
    roar = drive(roar * curve(d, (0, 0), (0.25, 1), (1.4, 0.8), (d, 0)), 4)
    beats = mix((heartbeat(0.13, 60), 0), (heartbeat(0.13, 60), 0.4), (heartbeat(0.12, 62), 0.75), (heartbeat(0.12, 64), 1.05))
    gust = whoosh(1.2, 200, 3000, 1.5, 0.3, "pink", 0.3)
    return reverb(mix((roar, 0.05, 0.7), (beats, 0, 1.0), (gust, 0, 0.5)), 1.5, 0.5, 0.25, 3000)


@sound("heartbeat", "heavenly", "Heartbeat")
def _(v):
    return heartbeat(0.16, 58)


@sound("flash_step", "heavenly", "Flash step", 3)
def _(v):
    snap = hp(noise(0.02), 3000) * env(0.02, 0.0002, 0.004)
    rush = whoosh(0.35, rnd(800, 1200), rnd(5000, 8000), 2.0, 0.25, "white", 0.18)
    tail = whoosh(0.3, 3000, 600, 1.5, 0.2, "pink", 0.3) * 0.4
    return mix((snap, 0, 0.8), (rush, 0), (tail, 0.12))


@sound("crush_hit", "heavenly", "Crushing Blow", 2)
def _(v):
    body = thump(0.8, 130, 32, 0.08, 0.3, 0.8)
    crack = hp(noise(0.1), 1000) * env(0.1, 0.0003, 0.02) * 1.2
    b = boom(1.2, 800, 0.3, 45, 0.6, 3.0)
    debris = grains(0.8, 40, lambda: bp(noise(0.04), rnd(600, 3000), rnd(3500, 6000)) * env(0.04, 0.001, 0.01) * rnd(0.2, 0.6))
    return reverb(mix((body, 0), (crack, 0), (b, 0.002, 0.8), (debris, 0.05)), 1.0, 0.35, 0.2, 3500)


@sound("leap_slam", "heavenly", "Ground slam")
def _(v):
    b = boom(1.8, 400, 0.55, 35, 1.2, 3.5)
    crunch = lp(noise(0.3, "pink"), 2500) * env(0.3, 0.001, 0.07)
    rubble = grains(1.5, 60, lambda: lp(noise(0.06), rnd(500, 2500)) * env(0.06, 0.001, 0.02) * rnd(0.2, 0.7), lambda: abs(rng_normal()) * SR * 0.4)
    return reverb(mix((b, 0), (crunch, 0, 0.8), (rubble, 0.05, 0.7)), 1.6, 0.6, 0.25, 2500)


def rng_normal():
    from synth import rng
    return rng.standard_normal()


# ============================================================== cursed tools

@sound("blade_slash", "tools", "Blade slashes", 3)
def _(v):
    sw = whoosh(0.22, rnd(1500, 2500), rnd(7000, 10000), 2.5, 0.35, "white", 0.18)
    cut = bp(noise(0.06), 2000, 6000) * env(0.06, 0.0005, 0.012) * 0.6
    ring = metal(0.4, rnd(2800, 3600), 0.08, 1.0) * 0.12
    return mix((sw, 0), (cut, 0.07), (ring, 0.07))


@sound("soul_cut", "tools", "Soul is cut")
def _(v):
    glass = sum(osc(rnd(2500, 7000), 0.9) * env(0.9, 0.0005, rnd(0.08, 0.3)) * rnd(0.2, 0.5) for _ in range(10))
    breath = formant(noise(0.9, "pink"), ["u", "i", "u"], q=10) * curve(0.9, (0, 0), (0.2, 1), (0.9, 0)) * 1.5
    sl = whoosh(0.25, 2000, 9000, 2.5, 0.3, "white", 0.2)
    return reverb(mix((sl, 0), (glass, 0.06, 0.5), (breath, 0.05, 0.6)), 1.4, 0.6, 0.35, 7000)


@sound("nullify", "tools", "Cursed energy nullified")
def _(v):
    d = 1.0
    shimmer = sum(osc(f * curve(d, (0, 1), (d, 0.5), kind="exp"), d) * 0.15 for f in (1800, 2400, 3100, 4200))
    shimmer *= curve(d, (0, 1), (d, 0))
    lock = metal(0.6, 700, 0.12, 0.8) * 0.5
    thud = thump(0.5, 100, 40, 0.06, 0.15, 0.2)
    return reverb(mix((shimmer, 0), (lock, 0.35), (thud, 0.35)), 1.0, 0.35, 0.25, 5000)


@sound("staff_whoosh", "tools", "Playful Cloud whirls", 3)
def _(v):
    w = whoosh(0.32, rnd(250, 400), rnd(1500, 2200), 1.4, 0.45, "pink", 0.22)
    rattle = metal(0.2, rnd(1400, 1800), 0.04, 0.6) * 0.1
    return mix((w, 0), (rattle, 0.15))


@sound("staff_spin", "tools", "Playful Cloud spins up")
def _(v):
    parts = [(whoosh(0.3, 300 + 80 * k, 1800 + 300 * k, 1.4, 0.45, "pink", 0.22), k * 0.13, 0.6 + 0.1 * k) for k in range(5)]
    return mix(*parts)


@sound("ratio_hit", "tools", "Ratio strike")
def _(v):
    body = thump(0.5, 160, 50, 0.04, 0.12, 0.8)
    wood = partials(0.3, [320, 870, 1650], [0.06, 0.03, 0.02], [1, 0.5, 0.3]) * 0.5
    return drive(mix((body, 0), (wood, 0)), 1.5)


@sound("ratio_perfect", "tools", "7:3 critical")
def _(v):
    body = thump(0.8, 150, 38, 0.06, 0.25, 1.0)
    crack = hp(noise(0.06), 1500) * env(0.06, 0.0003, 0.012) * 1.5
    ring = bell(1.4, 880, 0.35) * 0.35
    b = boom(1.0, 700, 0.25, 45, 0.5, 3.0)
    return reverb(mix((body, 0), (crack, 0), (b, 0.003, 0.7), (ring, 0.01)), 1.2, 0.4, 0.25, 5000)


@sound("quickdraw_ready", "tools", "Blade readied")
def _(v):
    click = metal(0.25, 2600, 0.03, 1.2) * 0.6
    slide = bp(noise(0.25), 3000, 9000) * curve(0.25, (0, 0), (0.05, 1), (0.25, 0)) * 0.3
    return mix((slide, 0), (click, 0.16))


@sound("quickdraw_cut", "tools", "Quick draw")
def _(v):
    sw = whoosh(0.18, 3000, 12000, 3.0, 0.4, "white", 0.15) * 1.2
    ring = metal(1.4, 1900, 0.45, 1.3) * 0.35
    hiss = hp(noise(0.6), 6000) * env(0.6, 0.001, 0.15) * 0.2
    return reverb(mix((sw, 0), (ring, 0.05), (hiss, 0.05)), 1.2, 0.5, 0.3, 9000)


@sound("quickdraw_dash", "tools", "Dash")
def _(v):
    return whoosh(0.5, 400, 4000, 1.6, 0.3, "pink", 0.22)


def chain_link():
    """One link knocking another: heavier and lower than a bell, with the fizz rolled off."""
    return lp(metal(0.12, rnd(900, 1600), 0.03, 0.5), 6000) * rnd(0.3, 0.8)


@sound("chain_throw", "tools", "Chain thrown")
def _(v):
    rattle = grains(0.5, 80, chain_link) * curve(0.5, (0, 1), (0.5, 0.2))
    w = whoosh(0.5, 500, 4000, 1.6, 0.3, "white", 0.25) * 0.6
    return mix((rattle, 0), (w, 0))


@sound("chain_hook", "tools", "Chain yanks")
def _(v):
    clank = metal(0.5, 900, 0.12, 1.0) * 0.8
    yank = grains(0.3, 120, chain_link)
    thud = thump(0.3, 140, 60, 0.03, 0.08, 0.3) * 0.7
    return mix((clank, 0), (thud, 0), (yank, 0.04))


@sound("chain_grapple", "tools", "Chain pulls taut")
def _(v):
    d = 0.7
    creak = sweep(noise(d), curve(d, (0, 600), (d, 1200)), 12) * 3 * curve(d, (0, 0.2), (0.3, 1), (d, 0))
    zip_ = grains(0.5, 120, chain_link) * curve(0.5, (0, 0.3), (0.5, 1))
    return mix((creak, 0), (zip_, 0.15))


@sound("dragon_guard", "tools", "Dragon-Bone guards", 2)
def _(v):
    clunk = metal(0.5, rnd(380, 460), 0.1, 0.6)
    bone = partials(0.25, [rnd(500, 650), rnd(1300, 1500)], [0.04, 0.02], [1, 0.5]) * 0.6
    thud = thump(0.3, 120, 50, 0.03, 0.08, 0.2) * 0.8
    return drive(mix((clunk, 0, 0.7), (bone, 0), (thud, 0)), 1.5)


@sound("dragon_release", "tools", "Stored force released")
def _(v):
    d = 1.6
    growl = formant(osc(curve(d, (0, 60), (d, 45)), d, "saw") + 0.4 * noise(d, "pink"), ["a", "o", "u"], q=4)
    growl = drive(growl * env(d, 0.01, 0.35), 4) * 0.5
    b = boom(1.6, 800, 0.4, 42, 1.0, 3.5)
    snap = partials(0.2, [700, 1800, 3100], [0.03, 0.02, 0.01]) * 0.6
    return reverb(mix((snap, 0), (b, 0.005), (growl, 0.01)), 1.3, 0.45, 0.25, 3000)


@sound("parry_perfect", "tools", "Perfect parry")
def _(v):
    clang = metal(1.8, 1250, 0.7, 1.4)
    shine = bell(1.8, 2490, 0.6) * 0.35
    w = whoosh(0.35, 1500, 6000, 2, 0.5, "white", 0.2) * 0.5
    sub = thump(0.4, 120, 50, 0.04, 0.1, 0) * 0.6
    return reverb(mix((w, 0), (clang, 0.02, 0.9), (shine, 0.02), (sub, 0.02)), 1.8, 0.7, 0.3, 9000)


@sound("parry_good", "tools", "Parry")
def _(v):
    return reverb(add(metal(0.8, 1050, 0.25, 1.1), thump(0.3, 120, 50, 0.04, 0.08, 0) * 0.5), 0.9, 0.3, 0.2, 7000)


@sound("parry_miss", "tools", "Mistimed parry")
def _(v):
    return add(lp(metal(0.4, 520, 0.06, 0.4), 2500) * 0.8, thump(0.25, 90, 50, 0.03, 0.06, 0.1) * 0.5)


@sound("katana_charge", "tools", "Cursed energy fills the blade")
def _(v):
    d = 1.2
    f = curve(d, (0, 180), (d, 520), kind="exp")
    hum = osc(f, d, "saw") * 0.2 + osc(f * 1.5, d) * 0.3 + osc(f * 2.01, d) * 0.2
    sizzle = crackle(d, 80, 3000, 9000) * curve(d, (0, 0), (d, 1)) * 0.4
    return (lp(hum, 3500) + sizzle) * curve(d, (0, 0), (0.3, 0.6), (d - 0.25, 1), (d, 0))


@sound("yuta_slash", "tools", "Cursed energy slash")
def _(v):
    sw = whoosh(0.4, 600, 6000, 1.8, 0.3, "pink", 0.2) * 1.2
    energy = drive(osc(curve(1.0, (0, 300), (1.0, 120), kind="exp"), 1.0, "saw") * env(1.0, 0.005, 0.3), 2.5) * 0.3
    sizzle = crackle(1.0, 100, 2500, 9000) * env(1.0, 0.01, 0.35) * 0.6
    return reverb(mix((sw, 0), (lp(energy, 2500), 0.03), (sizzle, 0.03)), 1.2, 0.45, 0.25, 6000)


@sound("crescent_hit", "tools", "Slash connects")
def _(v):
    cut = bp(noise(0.12), 1500, 8000) * env(0.12, 0.0005, 0.03)
    zap = crackle(0.4, 150, 2500, 9000) * env(0.4, 0.002, 0.1) * 0.6
    body = thump(0.4, 140, 50, 0.04, 0.1, 0.2) * 0.8
    return mix((cut, 0), (zap, 0), (body, 0))


@sound("nail_throw", "tools", "Nails thrown")
def _(v):
    parts = [(osc(curve(0.18, (0, rnd(2500, 3200)), (0.18, rnd(1500, 2000)), kind="exp"), 0.18) * curve(0.18, (0, 0), (0.05, 0.5), (0.18, 0)) * 0.4
              + bp(noise(0.18), 3000, 9000) * curve(0.18, (0, 0), (0.05, 0.4), (0.18, 0)), k * 0.035) for k in range(3)]
    return mix(*parts)


@sound("nail_stick", "tools", "Nail sticks", 3)
def _(v):
    thunk = partials(0.2, [rnd(300, 380), rnd(800, 950)], [0.03, 0.015], [1, 0.4])
    tick = metal(0.3, rnd(3200, 4000), 0.05, 0.8) * 0.25
    return mix((thunk, 0), (tick, 0), (thump(0.15, 200, 80, 0.02, 0.03, 0.4) * 0.6, 0))


@sound("resonance_start", "tools", "The straw doll stirs")
def _(v):
    d = 1.1
    creak = sweep(noise(d), curve(d, (0, 350), (d, 250)), 15) * 3 * curve(d, (0, 0), (0.3, 1), (d, 0))
    swell = lp(osc(55, d, "saw") + osc(55.7, d, "saw"), 400) * curve(d, (0, 0), (d, 1)) * 0.35
    return reverb(creak * 0.5 + swell, 1.0, 0.45, 0.3, 2500)


@sound("resonance_beat", "tools", "Resonance", 3)
def _(v):
    hammer = thump(0.5, rnd(170, 190), 60, 0.03, 0.08, 1.0)
    nail = metal(0.6, rnd(1700, 2100), 0.18, 1.0) * 0.4
    pulse = thump(0.7, 80, 35, 0.08, 0.25, 0) * 0.9
    return reverb(mix((hammer, 0), (nail, 0), (pulse, 0.05)), 1.0, 0.35, 0.25, 3500)


@sound("resonance_miss", "tools", "Resonance falters")
def _(v):
    return add(lp(thump(0.3, 140, 70, 0.03, 0.06, 0.3), 1200) * 0.8, lp(metal(0.2, 900, 0.03, 0.3), 2000) * 0.2)


@sound("resonance_finisher", "tools", "Resonance - flawless")
def _(v):
    hammer = thump(0.6, 200, 50, 0.04, 0.12, 1.2)
    b = boom(2.0, 600, 0.6, 38, 1.2, 3.5)
    ring = bell(2.0, 740, 0.7) * 0.3
    pulse = mix((heartbeat(0.14, 50, 1.2), 0.25))
    return reverb(mix((hammer, 0), (b, 0.01), (ring, 0.01), (pulse, 0)), 2.0, 0.8, 0.3, 3000)


# ============================================================== QTE cues (UI)

@sound("qte_cue", "qte", "Get ready")
def _(v):
    return metal(0.3, 2900, 0.05, 0.8) * 0.8


@sound("qte_perfect", "qte", "Perfect")
def _(v):
    return reverb(mix((bell(1.0, 1318, 0.35), 0), (bell(1.0, 1760, 0.35) * 0.8, 0.06)), 0.8, 0.3, 0.2, 9000)


@sound("qte_good", "qte", "Good")
def _(v):
    return bell(0.7, 988, 0.22)


@sound("qte_miss", "qte", "Miss")
def _(v):
    return lp(osc(curve(0.3, (0, 220), (0.3, 150), kind="exp"), 0.3, "tri"), 1500) * env(0.3, 0.003, 0.09)


# ============================================================== curses

def voice(d, f0, f1, vowels, rough=0.5, q=6, vib=5.0, vib_amt=0.03):
    f = curve(d, (0, f0), (d, f1), kind="exp") * (1 + vib_amt * osc(vib, d))
    src = osc(f, d, "saw") + osc(f * 1.01, d, "saw") * 0.6 + rough * noise(d, "pink")
    return formant(src, vowels, q=q)


@sound("curse_ambient", "curse", "Curse murmurs", 3)
def _(v):
    d = rnd(1.8, 2.6)
    whisper = formant(noise(d, "pink"), [["a", "i", "u", "o"], ["o", "e", "a"], ["u", "a", "i", "e"]][v], q=9) * 2
    groan = voice(d, rnd(70, 90), rnd(55, 70), ["o", "u"], 0.4, 5) * 0.3
    a = curve(d, (0, 0), (0.4, 1), (d - 0.4, 0.8), (d, 0))
    return reverb((gate(whisper, 6, 0.7, 0.03) + groan) * a, 1.6, 0.7, 0.4, 3000)


@sound("curse_hurt", "curse", "Curse hurts", 3)
def _(v):
    d = 0.45
    shriek = voice(d, rnd(300, 420), rnd(180, 240), ["e", "a"], 1.0, 4, 30, 0.08)
    gurgle = sweep(noise(d, "pink"), 300 + 250 * osc(rnd(18, 30), d), 4) * 1.5
    return drive((shriek * 0.6 + gurgle * 0.5) * env(d, 0.005, 0.15), 3)


@sound("curse_death", "curse", "Curse dissolves", 2)
def _(v):
    d = 2.0
    wail = voice(d, rnd(260, 320), rnd(70, 90), ["a", "o", "u"], 0.7, 5, 6, 0.05) * curve(d, (0, 0), (0.1, 1), (d, 0))
    hiss = hp(noise(d), 2500) * curve(d, (0, 0), (0.4, 0.6), (d, 0)) * 0.4
    crumble = grains(1.5, 40, lambda: lp(noise(0.04), rnd(600, 2000)) * env(0.04, 0.001, 0.012) * rnd(0.2, 0.6))
    return reverb(mix((drive(wail, 2.5) * 0.6, 0), (hiss, 0), (crumble, 0.3)), 2.0, 0.8, 0.4, 3000)


@sound("curse_sealed", "curse", "Curse sealed")
def _(v):
    d = 0.9
    choke = voice(d, 200, 60, ["a", "u"], 0.6, 5) * curve(d, (0, 1), (d, 0)) * 0.5
    lock = metal(0.7, 600, 0.15, 0.7) * 0.6
    return reverb(mix((drive(choke, 2), 0), (lock, 0.15)), 1.0, 0.35, 0.3, 4000)


@sound("curse_reveal", "curse", "Something sheds its skin")
def _(v):
    d = 1.9
    rise = voice(d, rnd(70, 85), rnd(150, 180), ["u", "o", "a"], 0.8, 7, 5, 0.06) * curve(d, (0, 0), (0.55, 1), (0.75, 0.9), (d, 0))
    rip = grains(0.7, 90, lambda: bp(noise(0.03), rnd(500, 1500), rnd(2500, 5000)) * env(0.03, 0.0005, 0.01) * rnd(0.3, 1))
    crack = grains(0.6, 22, lambda: partials(0.09, [rnd(300, 900), rnd(1200, 2400)], [0.02, 0.01]) * rnd(0.4, 1))
    hit = thump(0.9, 110, 32, 0.08, 0.35, 0.3)
    whole = reverb(mix((drive(rise, 4) * 0.7, 0), (rip, 0.1, 0.7), (crack, 0.15, 0.8), (hit, 0.5, 1.0), (reverse(whoosh(0.5, 200, 2500, 1.4, 0.4, "pink", 0.3)), 0, 0.5)), 2.0, 0.8, 0.35, 3500)
    return fade(whole[:n(3.0)], 0.001, 0.5)   # the first three seconds of it


@sound("wailer_cry", "curse", "Wailer screams")
def _(v):
    d = 1.7
    f = curve(d, (0, 240), (0.5, 420), (1.5, 980), (d, 1050)) * (1 + 0.05 * osc(9, d))
    src = osc(f, d, "saw") * 0.5 + osc(f * 1.013, d, "tri") + noise(d, "pink") * curve(d, (0, 0.1), (d, 0.7))
    w = formant(src, ["o", "a", "e", "i"], q=6) * curve(d, (0, 0), (0.12, 0.5), (1.5, 1), (d, 0))
    return reverb(drive(w, 3) * 0.8, 1.6, 0.7, 0.35, 5000)


@sound("doll_wail", "curse", "Weeping Doll wails")
def _(v):
    d = 2.2
    f = curve(d, (0, 520), (0.4, 700), (1.2, 600), (d, 380)) * (1 + 0.04 * osc(7, d))
    src = osc(f, d, "tri") + osc(f * 2, d) * 0.3 + noise(d, "pink") * 0.3
    sob = 0.6 + 0.4 * (osc(4.5, d) > 0.3)
    w = formant(src, ["i", "e", "i", "u"], q=7) * sob * curve(d, (0, 0), (0.15, 1), (d, 0))
    return reverb(drive(w, 2) * 0.8, 2.0, 0.9, 0.45, 5000)


@sound("eye_charge", "curse", "Hundred eyes focus")
def _(v):
    d = 1.2
    whine = osc(curve(d, (0, 400), (d, 1800), kind="exp") * (1 + 0.02 * osc(30, d)), d) * 0.4
    flutter = gate(bp(noise(d), 800, 3000), 40, 0.5) * curve(d, (0, 0.2), (d, 1))
    return (whine + flutter * 0.8) * curve(d, (0, 0), (d * 0.9, 1), (d, 0.7))


@sound("eye_beam", "curse", "Gaze beam")
def _(v):
    d = 1.0
    beam = drive(osc(220, d, "saw") + osc(221.5, d, "saw") + osc(440, d, "square") * 0.3, 2) * env(d, 0.005, 0.4)
    sizzle = crackle(d, 200, 3000, 9000) * env(d, 0.005, 0.4)
    return lp(beam, 3000) * 0.5 + sizzle * 0.8


@sound("neck_lunge", "curse", "Neck stretches")
def _(v):
    d = 0.6
    creak = sweep(noise(d), curve(d, (0, 300), (d, 900), kind="exp"), 14) * 3
    w = whoosh(d, 300, 2500, 1.5, 0.6, "pink", 0.25) * 0.6
    return creak * curve(d, (0, 0), (0.4, 1), (d, 0.3)) + w


@sound("neck_bite", "curse", "Bite")
def _(v):
    snap = add(partials(0.15, [900, 2100], [0.02, 0.01]), hp(noise(0.05), 2000) * env(0.05, 0.0005, 0.01))
    crunch = grains(0.2, 100, lambda: lp(noise(0.02), rnd(1500, 4000)) * env(0.02, 0.0005, 0.006))
    return mix((snap, 0), (crunch, 0.01, 0.7), (thump(0.25, 150, 60, 0.03, 0.06, 0.2) * 0.6, 0))


@sound("flesh_slash", "curse", "Flesh blade")
def _(v):
    sw = whoosh(0.3, 600, 4000, 2, 0.4, "pink", 0.2)
    wet = sweep(noise(0.25, "pink"), (1500, 400), 4) * env(0.25, 0.005, 0.07) * 1.5
    return mix((sw, 0), (wet, 0.1, 0.6))


@sound("flesh_morph", "curse", "Flesh reshapes")
def _(v):
    d = 1.2
    squelch = sweep(noise(d, "pink"), 500 + 450 * osc(curve(d, (0, 3), (d, 9)), d), 5) * 2
    pops = grains(d, 15, lambda: osc(curve(0.04, (0, rnd(200, 400)), (0.04, rnd(600, 1000))), 0.04) * env(0.04, 0.001, 0.012) * 0.4)
    return (squelch + pops) * curve(d, (0, 0), (0.2, 1), (d, 0))


@sound("teke_skitter", "curse", "Something skitters", 3)
def _(v):
    parts = [(partials(0.04, [rnd(1200, 2000), rnd(3000, 4500)], [0.008, 0.004]) * rnd(0.4, 1), k * rnd(0.03, 0.05)) for k in range(4)]
    return mix(*parts)


@sound("teke_lunge", "curse", "Teke Teke lunges")
def _(v):
    d = 0.8
    shriek = voice(d, 700, 1100, ["i", "e"], 0.8, 5, 25, 0.06) * env(d, 0.01, 0.25)
    w = whoosh(d, 500, 3500, 1.5, 0.3, "white", 0.25) * 0.6
    return mix((drive(shriek, 2.5) * 0.5, 0), (w, 0))


@sound("cinder_charge", "curse", "Flames gather")
def _(v):
    d = 1.3
    roar = sweep(noise(d, "brown"), curve(d, (0, 200), (d, 1200)), kind="lp") * curve(d, (0, 0), (d, 1)) * 1.5
    cr = crackle(d, 120, 1500, 7000) * curve(d, (0, 0.2), (d, 1)) * 0.6
    return roar + cr


@sound("cinder_erupt", "curse", "Eruption")
def _(v):
    b = boom(2.2, 500, 0.7, 38, 1.2, 3.0)
    fire = lp(noise(2.0, "pink"), 1800) * env(2.0, 0.02, 0.7) * 0.6
    cr = crackle(2.0, 150, 1500, 8000) * env(2.0, 0.02, 0.8) * 0.5
    return reverb(mix((b, 0), (fire, 0), (cr, 0.05)), 1.8, 0.7, 0.3, 2500)


@sound("cinder_fireball", "curse", "Fireball")
def _(v):
    w = whoosh(0.8, 200, 1500, 1.2, 0.35, "brown", 0.3) * 1.2
    cr = crackle(0.8, 120, 1500, 7000) * env(0.8, 0.02, 0.3) * 0.5
    return w + cr


@sound("bearer_charge", "curse", "A finger's power swells")
def _(v):
    d = 2.0
    f = curve(d, (0, 45), (d, 90), kind="exp")
    drone = drive(osc(f, d, "saw") + osc(f * 1.007, d, "saw") + osc(f * 2, d) * 0.5, 2.5)
    rise = sweep(noise(d, "pink"), (150, 2500), 2) * 1.2
    return reverb(lp(drone, 1500) * curve(d, (0, 0), (d, 1)) * 0.6 + rise * curve(d, (0, 0), (d, 0.8)), 1.5, 0.6, 0.3, 3000)


@sound("bearer_summon", "curse", "Something answers the call")
def _(v):
    d = 1.8
    choir = sum(voice(d, f, f * 0.97, ["o", "a", "o"], 0.3, 8, 4, 0.01) * a for f, a in [(98, 1), (147, 0.7), (196, 0.5), (233, 0.4)])
    return reverb(choir * curve(d, (0, 0), (0.6, 1), (d, 0)) * 0.4, 2.2, 1.0, 0.45, 3000)


@sound("bearer_beam", "curse", "Cursed beam")
def _(v):
    b = boom(1.8, 700, 0.5, 40, 1.0, 3.0)
    beam = drive(osc(110, 1.6, "saw") + osc(165, 1.6, "saw") + noise(1.6, "pink") * 0.5, 3) * env(1.6, 0.01, 0.5)
    return reverb(mix((b, 0), (lp(beam, 2500) * 0.5, 0)), 1.6, 0.6, 0.3, 3000)


@sound("grove_roots", "curse", "Roots tear through the ground")
def _(v):
    d = 1.3
    creaks = grains(d, 12, lambda: sweep(noise(0.3), (rnd(200, 500), rnd(500, 900)), 12) * 3 * env(0.3, 0.02, 0.1))
    rumble = lp(noise(d, "brown"), 150) * curve(d, (0, 0), (0.3, 1), (d, 0)) * 0.8
    dirt = grains(d, 50, lambda: lp(noise(0.05), rnd(500, 2000)) * env(0.05, 0.001, 0.015) * rnd(0.2, 0.6))
    return creaks + rumble + dirt


@sound("grove_spike", "curse", "Root spike")
def _(v):
    crack = add(partials(0.3, [180, 520, 1100], [0.08, 0.04, 0.02]) * 0.8, hp(noise(0.06), 1500) * env(0.06, 0.0005, 0.015))
    burst = lp(noise(0.4, "pink"), 2500) * env(0.4, 0.002, 0.1)
    return drive(mix((crack, 0), (burst, 0, 0.7), (thump(0.4, 120, 45, 0.04, 0.1, 0) * 0.7, 0)), 1.5)


@sound("tide_charge", "curse", "Water churns")
def _(v):
    d = 1.1
    gurgle = sweep(noise(d, "pink"), 400 + 300 * osc(curve(d, (0, 5), (d, 14)), d), 6) * 2
    bubbles = grains(d, 30, lambda: osc(curve(0.03, (0, rnd(300, 600)), (0.03, rnd(900, 1600)), kind="exp"), 0.03) * env(0.03, 0.001, 0.01) * 0.4)
    return (gurgle + bubbles) * curve(d, (0, 0), (d, 1))


@sound("tide_wave", "curse", "A wave crashes")
def _(v):
    d = 2.0
    crash = sweep(noise(d, "pink"), curve(d, (0, 600), (0.3, 5000), (d, 1500)), kind="lp") * curve(d, (0, 0), (0.25, 1), (d, 0)) * 1.5
    b = thump(1.0, 80, 35, 0.15, 0.4, 0) * 0.8
    spray = hp(noise(d), 4000) * curve(d, (0, 0), (0.3, 0.5), (d, 0)) * 0.4
    return reverb(mix((crash, 0), (b, 0.2), (spray, 0.2)), 1.5, 0.6, 0.3, 4000)


@sound("grub_burrow", "curse", "Something burrows", 2)
def _(v):
    d = 0.6
    return grains(d, 70, lambda: lp(noise(0.04), rnd(400, 1500)) * env(0.04, 0.001, 0.012) * rnd(0.3, 0.8)) + lp(noise(d, "brown"), 120) * 0.4 * curve(d, (0, 0), (0.2, 1), (d, 0))


@sound("grub_emerge", "curse", "Something bursts from the ground")
def _(v):
    burst = lp(noise(0.5, "pink"), 2000) * env(0.5, 0.002, 0.12) * 1.2
    dirt = grains(0.7, 60, lambda: lp(noise(0.05), rnd(500, 2200)) * env(0.05, 0.001, 0.015) * rnd(0.2, 0.7))
    screech = voice(0.4, 600, 400, ["i", "e"], 0.8, 5, 20, 0.05) * env(0.4, 0.01, 0.12) * 0.3
    return mix((burst, 0), (dirt, 0), (thump(0.4, 110, 45, 0.04, 0.1, 0.2) * 0.8, 0), (screech, 0.08))


@sound("glutton_burst", "curse", "Glutton bursts")
def _(v):
    b = boom(1.4, 700, 0.35, 50, 0.8, 2.5)
    wet = sweep(noise(0.8, "pink"), (2000, 300), 3) * env(0.8, 0.003, 0.2) * 1.5
    splat = grains(0.8, 30, lambda: sweep(noise(0.08, "pink"), (rnd(800, 1500), 300), 4) * env(0.08, 0.002, 0.03) * 0.8)
    return reverb(mix((b, 0), (wet, 0), (splat, 0.05)), 1.2, 0.4, 0.25, 3000)


@sound("web_shot", "curse", "Web shot")
def _(v):
    thwip = osc(curve(0.2, (0, 1800), (0.2, 500), kind="exp"), 0.2) * env(0.2, 0.002, 0.06) * 0.6
    sticky = bp(noise(0.25), 1500, 5000) * env(0.25, 0.005, 0.06)
    return mix((thwip, 0), (sticky, 0.02))


@sound("kuchisake_whisper", "curse", "A whisper close by")
def _(v):
    d = 1.5
    w = formant(noise(d, "pink"), ["a", "i", "a", "e", "u"], q=10) * 2.5
    w = gate(w, 7, 0.75, 0.025) * curve(d, (0, 0), (0.2, 1), (d - 0.3, 0.8), (d, 0))
    return reverb(w, 1.4, 0.6, 0.45, 4000)


@sound("kuchisake_blink", "curse", "She vanishes")
def _(v):
    return mix((reverse(whoosh(0.4, 500, 5000, 1.8, 0.3, "white", 0.25)), 0), (metal(0.3, 2200, 0.05, 0.8) * 0.3, 0.35))


# ============================================================== batch three: Kashimo, Mei Mei, Black Rope, Kamutoke

def zap(d, f0=3000, f1=1200, rate=120):
    """A short electric arc: gated bright noise plus a falling chirp and crackle."""
    arc = gate(hp(noise(d), 2500), rate, 0.6) * env(d, 0.001, d * 0.35)
    chirp = osc(curve(d, (0, f0), (d, f1), kind="exp"), d) * env(d, 0.001, d * 0.3) * 0.35
    return arc + chirp + crackle(d, 200, 2500, 9000) * env(d, 0.001, d * 0.4) * 0.6


@sound("static_build", "tools", "Static builds")
def _(v):
    return mix((zap(0.22, 1800, 3200, 160), 0), (osc(curve(0.25, (0, 120), (0.25, 160)), 0.25, "saw") * env(0.25, 0.005, 0.08) * 0.15, 0))


@sound("discharge", "tools", "Discharge")
def _(v):
    snap = hp(noise(0.03), 3000) * env(0.03, 0.0002, 0.006) * 2
    burst = zap(0.7, 5000, 900, 200) * 1.2
    buzz = gate(lp(osc(60, 1.0, "saw") + osc(120.5, 1.0, "saw") * 0.5, 2500), 30, 0.7) * env(1.0, 0.005, 0.35) * 0.35
    body = thump(0.5, 140, 50, 0.04, 0.12, 0) * 0.8
    return reverb(mix((snap, 0), (burst, 0), (buzz, 0.02), (body, 0)), 1.2, 0.4, 0.25, 6000)


@sound("arc_jump", "tools", "Lightning arcs")
def _(v):
    return mix((zap(0.3, 4200, 1500, 180), 0), (thump(0.25, 160, 70, 0.03, 0.06, 0.4) * 0.5, 0))


@sound("axe_windup", "tools", "The axe is wound back")
def _(v):
    d = 1.0
    creak = sweep(noise(d), curve(d, (0, 250), (d, 420)), 14) * 3 * curve(d, (0, 0), (0.3, 1), (d, 0.4))
    air = whoosh(d, 150, 900, 1.3, 0.75, "pink", 0.35) * 0.6
    scrape = bp(noise(0.35), 2500, 6000) * curve(0.35, (0, 0), (0.1, 0.4), (0.35, 0)) * 0.5
    return mix((creak, 0, 0.6), (air, 0), (scrape, 0.05))


@sound("axe_cleave", "tools", "Axe cleaves")
def _(v):
    d = 0.7
    swing = sweep(noise(d, "pink"), curve(d, (0, 300), (0.35, 2400), (d, 400), kind="exp"), 1.5) * curve(d, (0, 0), (0.35, 1), (d, 0)) * 3
    thud = thump(0.6, 120, 40, 0.05, 0.18, 0.5)
    ring = metal(0.8, 680, 0.2, 0.7) * 0.25
    return reverb(mix((swing, 0), (thud, 0.32), (ring, 0.32)), 1.0, 0.35, 0.2, 4000)


@sound("axe_hit", "tools", "Axe bites", 2)
def _(v):
    thud = thump(0.45, rnd(130, 150), 45, 0.05, 0.12, 0.7)
    clank = lp(metal(0.4, rnd(500, 600), 0.08, 0.6), 4000) * 0.5
    crunch = grains(0.15, 120, lambda: lp(noise(0.02), rnd(1200, 3000)) * env(0.02, 0.0005, 0.006))
    return drive(mix((thud, 0), (clank, 0), (crunch, 0.005, 0.7)), 1.6)


def caw(d=0.32, f0=420, f1=300):
    v_ = voice(d, f0, f1, ["a", "ah"], 1.4, 5, 55, 0.06)
    rasp = 0.6 + 0.4 * osc(70, d, "square")
    return drive(v_ * rasp * curve(d, (0, 0), (0.03, 1), (d * 0.6, 0.8), (d, 0)), 3)


@sound("crow_caw", "tools", "Crows caw", 3)
def _(v):
    parts = [(caw(rnd(0.25, 0.35), rnd(380, 470), rnd(260, 320)), 0)]
    if v != 1:
        parts.append((caw(rnd(0.22, 0.3), rnd(400, 480), rnd(280, 330)) * 0.8, rnd(0.32, 0.4)))
    return reverb(mix(*parts), 1.0, 0.35, 0.25, 5000)


def flutter(d, rate=14):
    flaps = np.zeros(n(d))
    for k in range(int(d * rate)):
        fl = lp(noise(0.05, "pink"), 1800) * env(0.05, 0.004, 0.015)
        a = n(k / rate)
        flaps[a:a + len(fl)] += fl[:len(flaps) - a]
    return flaps


@sound("crow_peck", "tools", "Crow strikes")
def _(v):
    tick = add(partials(0.08, [2200, 3600], [0.012, 0.006]), hp(noise(0.03), 2500) * env(0.03, 0.0003, 0.006))
    return mix((tick, 0), (flutter(0.4) * 0.8, 0.02), (thump(0.2, 180, 80, 0.02, 0.04, 0.3) * 0.5, 0))


@sound("crow_burst", "tools", "Crow bursts")
def _(v):
    b = boom(1.2, 900, 0.3, 55, 0.8, 2.5)
    feathers = flutter(0.7, 30) * curve(0.7, (0, 1), (0.7, 0))
    screech = caw(0.3, 700, 380) * 0.5
    return reverb(mix((screech, 0), (b, 0.08), (feathers, 0.1, 0.8)), 1.2, 0.4, 0.25, 4000)


@sound("rope_lash", "tools", "Rope lashes")
def _(v):
    swish = whoosh(0.25, 400, 4500, 1.8, 0.7, "pink", 0.2)
    crack = hp(noise(0.02), 2500) * env(0.02, 0.0002, 0.003) * 2.2
    slap = bp(noise(0.08, "pink"), 500, 3000) * env(0.08, 0.001, 0.02)
    return mix((swish, 0), (crack, 0.18), (slap, 0.18, 0.7))


@sound("rope_miss", "tools", "Rope goes slack")
def _(v):
    return mix((lp(thump(0.25, 110, 60, 0.03, 0.06, 0.2), 1500) * 0.7, 0), (whoosh(0.3, 1500, 300, 1.5, 0.3, "pink", 0.3) * 0.4, 0))


def snap_string(f):
    d = 0.18
    return osc(curve(d, (0, f), (d, f * 0.6), kind="exp"), d) * env(d, 0.0005, 0.03)


@sound("unravel", "tools", "Technique unravels")
def _(v):
    pre = reverse(whoosh(0.4, 500, 4000, 1.6, 0.6, "pink", 0.3)) * 0.6
    snaps = mix(*[(snap_string(rnd(900, 2600)) * rnd(0.3, 0.8), 0.3 + k * rnd(0.025, 0.05)) for k in range(9)])
    thud = thump(0.6, 90, 35, 0.08, 0.25, 0.1) * 0.8
    hiss = hp(noise(0.8), 3000) * env(0.8, 0.01, 0.25) * 0.3
    return reverb(mix((pre, 0), (snaps, 0), (thud, 0.32), (hiss, 0.32)), 1.4, 0.5, 0.3, 5000)


def thunder(d, crack=1.0, cutoff=400, decay=0.9):
    """Rolling thunder: low-passed noise in irregular swells."""
    roll = lp(noise(d, "brown"), cutoff) * env(d, 0.01, decay) * curve(d, (0, 1), (d * 0.7, 1), (d, 0))
    swells = 0.6 + 0.4 * lp(np.abs(rng_normal_array(n(d))), 4)
    c = hp(noise(0.05), 2000) * env(0.05, 0.0003, 0.01) * crack
    return mix((roll * swells * 2.0, 0), (c, 0))


def rng_normal_array(m):
    from synth import rng
    return rng.standard_normal(m)


@sound("storm_gather", "tools", "A storm gathers")
def _(v):
    d = 2.6
    rumble = lp(noise(d, "brown"), 160) * curve(d, (0, 0), (1.6, 1), (d, 0)) * 1.5
    wind = sweep(noise(d, "pink"), 300 + 200 * osc(0.6, d), 2) * curve(d, (0, 0), (1.2, 0.8), (d, 0))
    return reverb(mix((rumble, 0), (wind, 0, 0.7)), 1.8, 0.8, 0.3, 2000)


@sound("thunder_pulse", "tools", "Thunder rolls")
def _(v):
    return reverb(thunder(1.4, 0.6, 500, 0.5), 1.6, 0.7, 0.35, 2500)


@sound("kamutoke_strike", "tools", "Lightning strikes", 2)
def _(v):
    snap = hp(noise(0.03), 3500) * env(0.03, 0.0002, 0.005) * 2.5
    sizzle = zap(0.5, 7000, 1500, 260) * 0.9
    b = boom(2.0, 700, 0.5, 40, 1.2, 3.5)
    roll = thunder(3.0, 0, 350, 1.2) * 0.7
    return reverb(mix((snap, 0), (sizzle, 0), (b, 0.01), (roll, 0.15)), 2.4, 1.0, 0.3, 3000)


@sound("kamutoke_fizzle", "tools", "The storm breaks apart")
def _(v):
    w = whoosh(1.0, 1500, 250, 1.4, 0.3, "pink", 0.35)
    fizz = crackle(0.8, 60, 2000, 7000) * env(0.8, 0.01, 0.25) * 0.4
    return mix((w, 0), (fizz, 0.05))


# ============================================================== stuns

@sound("stun", "tools", "Stunned")
def _(v):
    d = 1.2
    knock = thump(0.35, 180, 60, 0.04, 0.12, 0.6)
    # a woozy ring: two detuned bells whose pitch wobbles like a head swimming
    wob = 1 + 0.03 * osc(curve(d, (0, 7), (d, 3)), d)
    ring = (osc(1320 * wob, d) * 0.5 + osc(1980 * wob * 1.004, d) * 0.3 + osc(2640 * wob, d) * 0.15) * env(d, 0.004, 0.45)
    return reverb(mix((knock, 0, 1.0), (ring, 0.02, 0.35)), 0.9, 0.5, 0.25, 6000)


@sound("stun_resist", "tools", "Shrugs off the stun")
def _(v):
    return mix((whoosh(0.3, 1800, 600, 1.5, 0.2, "pink", 0.3) * 0.6, 0), (thump(0.2, 220, 120, 0.03, 0.06, 0.3) * 0.5, 0))


# ============================================================== Prison Realm

def wet(d, lo=300, hi=1400, q=4, amt=1.5):
    """A squelch: pink noise through a resonant band that slides."""
    return sweep(noise(d, "pink"), (lo, hi), q) * env(d, 0.01, d * 0.35) * amt


def blink(f=1.0):
    d = 0.18
    lid = sweep(noise(d, "pink"), (900 * f, 300 * f), 6) * env(d, 0.004, 0.05) * 1.6
    click = lp(noise(0.02), 2500) * env(0.02, 0.0005, 0.006)
    return mix((lid, 0), (click, 0.05, 0.5))


def creak(d, f0=90, f1=60, rough=40):
    """Flesh stretching: a low buzzy tone with jittered pitch."""
    jitter = 1 + 0.08 * lp(noise(d), rough)
    tone = osc(curve(d, (0, f0), (d, f1)) * jitter, d, "saw")
    return lp(tone, 900) * curve(d, (0, 0), (0.1, 1), (d - 0.1, 1), (d, 0))


@sound("gate_open", "prison", "The Prison Realm unfolds")
def _(v):
    d = 1.8
    unfold = mix((wet(0.5, 400, 1400), 0), (wet(0.45, 300, 1100), 0.3), (wet(0.5, 350, 1600), 0.62))
    stretch = creak(1.6, 70, 110) * 0.5
    drone = (osc(55, d) + osc(82.4, d) * 0.6) * curve(d, (0, 0), (0.8, 0.6), (d, 0)) * 0.6
    return reverb(mix((unfold, 0), (stretch, 0.1), (drone, 0.2)), 2.0, 0.8, 0.35, 2500)


@sound("gate_tick", "prison", "An eye opens", 3)
def _(v):
    return reverb(blink(0.8 + 0.2 * v), 0.8, 0.4, 0.3, 3000)


@sound("gate_fail", "prison", "The Prison Realm folds shut")
def _(v):
    fold = mix((wet(0.4, 1400, 400), 0), (wet(0.4, 1200, 300), 0.25))
    return reverb(mix((fold, 0), (thump(0.4, 120, 50, 0.05, 0.12, 0.3) * 0.6, 0.45)), 1.2, 0.5, 0.3, 2500)


@sound("seal", "prison", "Sealed in the Prison Realm")
def _(v):
    d = 2.6
    suck = reverse(whoosh(0.9, 300, 4000, 1.5, 0.5, "pink", 0.3)) * 0.8
    slam = mix((thump(0.6, 140, 35, 0.06, 0.25, 0.8), 0), (wet(0.35, 1600, 300, 5, 2.0), 0))
    b = boom(2.0, 400, 0.6, 38, 1.2, 2.5) * 0.8
    lock = mix((metal(0.6, 140, 0.5, 0.3) * 0.25, 0), (blink(0.6), 0.12))
    return reverb(mix((suck, 0), (slam, 0.85), (b, 0.86), (lock, 1.3)), 2.6, 1.0, 0.35, 2500, )


@sound("prison_release", "prison", "The Prison Realm opens")
def _(v):
    d = 1.6
    unf = mix((wet(0.5, 300, 1500), 0), (wet(0.45, 400, 1300), 0.2), (wet(0.5, 300, 1600), 0.4))
    air = whoosh(1.2, 300, 2500, 1.4, 0.35, "pink", 0.3) * 0.5
    return reverb(mix((unf, 0), (air, 0.3), (creak(1.0, 100, 60) * 0.35, 0)), 2.0, 0.7, 0.3, 3000)


@sound("prison_breakout", "prison", "Something breaks out of the Prison Realm")
def _(v):
    crack = mix(*[(lp(noise(0.05), 5000) * env(0.05, 0.0005, 0.015) * 1.5, t) for t in (0, 0.04, 0.09, 0.13)])
    b = boom(2.4, 900, 0.7, 40, 1.4, 3.5)
    tear = wet(0.7, 200, 2200, 3, 2.0)
    return reverb(mix((crack, 0), (b, 0.1), (tear, 0.12)), 2.4, 1.0, 0.3, 3500)


@sound("cube_crack", "prison", "The cube cracks", 2)
def _(v):
    snaps = mix(*[(hp(noise(0.04), 1800) * env(0.04, 0.0003, 0.01) * rnd(0.8, 1.4), t) for t in (0, rnd(0.05, 0.09), rnd(0.12, 0.2))])
    groan = creak(0.9, 85 + 10 * v, 55) * 0.6
    return reverb(mix((groan, 0), (snaps, 0.15)), 1.0, 0.5, 0.3, 4000)


@sound("reinforce", "prison", "The seal tightens")
def _(v):
    clench = wet(0.45, 1500, 350, 6, 1.8)
    t = thump(0.5, 110, 40, 0.05, 0.18, 0.5)
    return reverb(mix((clench, 0), (t, 0.1), (blink(0.7), 0.25)), 1.4, 0.6, 0.3, 2500)


@sound("prison_heartbeat", "prison", "A heartbeat in the walls")
def _(v):
    # two beats per second-and-a-bit, deep and wet: the realm is alive around you
    beats = mix((heartbeat(0.2, 45, 1.2), 0.05), (heartbeat(0.2, 45, 1.2), 1.15))
    return lp(beats, 300)


@sound("prison_drone", "prison", "The Prison Realm breathes")
def _(v):
    d = 6.0
    breath = lp(noise(d, "brown"), 260) * (0.6 + 0.4 * osc(1 / 3.0, d)) * 1.6
    tones = (osc(41.2 * (1 + 0.004 * osc(0.2, d)), d) + osc(61.7, d) * 0.5 + osc(98, d) * 0.12) * 0.5
    seep = grains(d, 1.2, lambda: wet(0.3, rnd(250, 500), rnd(700, 1200), 5, 0.4))
    return fade(mix((breath, 0), (tones, 0), (seep, 0)), 0.3, 0.3)


@sound("prison_blink", "prison", "Eyes blink in the walls", 3)
def _(v):
    return reverb(mix((blink(0.7 + 0.15 * v), 0), (blink(0.9), 0.07 + 0.03 * v)), 1.0, 0.5, 0.35, 2500)


# ============================================================== the last cursed items

@sound("worm_open", "tools", "The storage curse opens wide")
def _(v):
    gape = wet(0.5, 250, 900, 4, 1.6)
    groan = creak(0.6, 70, 110) * 0.5
    return reverb(mix((gape, 0), (groan, 0.05), (blink(0.6), 0.35)), 1.0, 0.5, 0.3, 2500)


@sound("worm_close", "tools", "The storage curse swallows")
def _(v):
    gulp = wet(0.35, 900, 250, 5, 1.8)
    return reverb(mix((gulp, 0), (thump(0.3, 110, 50, 0.04, 0.1, 0.3) * 0.5, 0.15)), 0.8, 0.4, 0.25, 2500)


@sound("veil_drop", "tools", "A veil falls")
def _(v):
    d = 3.0
    fall = sweep(noise(d, "pink"), (3000, 200), 1.5) * curve(d, (0, 0), (0.3, 1), (d, 0)) * 0.9
    drone = (osc(55 * curve(d, (0, 1.4), (d, 1)), d) + osc(82.5, d) * 0.4) * curve(d, (0, 0), (1.2, 0.8), (d, 0)) * 0.6
    land = boom(2.0, 300, 0.7, 40, 1.0, 2.0) * 0.6
    return reverb(mix((fall, 0), (drone, 0), (land, 2.0)), 2.6, 1.0, 0.4, 2500)


@sound("veil_lift", "tools", "The veil lifts")
def _(v):
    d = 2.0
    rise = sweep(noise(d, "pink"), (250, 2500), 1.5) * curve(d, (0, 0), (0.6, 0.8), (d, 0)) * 0.7
    return reverb(rise, 2.0, 0.8, 0.4, 3500)


@sound("broom_mount", "tools", "The broom lifts off")
def _(v):
    w = whoosh(0.8, 400, 3000, 1.4, 0.35, "pink", 0.3)
    swish = sweep(noise(0.25, "white"), (2000, 6000), 2) * env(0.25, 0.01, 0.08) * 0.5
    return reverb(mix((w, 0), (swish, 0.05)), 1.0, 0.4, 0.25, 6000)


@sound("medicine", "tools", "Throat medicine")
def _(v):
    gulps = mix((wet(0.18, 500, 300, 6, 1.4), 0), (wet(0.18, 520, 320, 6, 1.4), 0.3))
    chime = (osc(1568, 1.2) * 0.4 + osc(2093, 1.2) * 0.25) * env(1.2, 0.005, 0.5)
    return reverb(mix((gulps, 0), (chime, 0.6)), 1.4, 0.6, 0.35, 7000)


@sound("cloth", "tools", "Cloth rustles")
def _(v):
    return mix((sweep(noise(0.35, "pink"), (1500, 3500), 2) * env(0.35, 0.02, 0.12) * 0.8, 0),
               (sweep(noise(0.25, "pink"), (2000, 4000), 2) * env(0.25, 0.02, 0.08) * 0.5, 0.15))


# ============================================================== Ten Shadows

@sound("shadow_summon", "shadows", "Shikigami rises from the shadow")
def _(v):
    d = 1.3
    gulp = sweep(noise(d, "brown"), curve(d, (0, 120), (0.5, 500), (d, 200)), 3) * curve(d, (0, 0), (0.35, 1), (d, 0)) * 2.2
    rise = whoosh(1.0, 120, 1400, 1.2, 0.7, "pink", 0.35) * 0.7
    sub = thump(0.9, 70, 32, 0.15, 0.4, 0.05) * 0.8
    bubbles = grains(0.9, 25, lambda: osc(curve(0.05, (0, rnd(120, 220)), (0.05, rnd(300, 500))), 0.05) * env(0.05, 0.002, 0.02) * 0.35)
    return reverb(mix((gulp, 0), (rise, 0.25), (sub, 0), (bubbles, 0.1)), 1.4, 0.6, 0.35, 2500)


@sound("shadow_dismiss", "shadows", "Shikigami sinks into the shadow")
def _(v):
    d = 0.9
    sink = sweep(noise(d, "brown"), curve(d, (0, 600), (d, 90), kind="exp"), 3) * curve(d, (0, 1), (d, 0)) * 2
    gl = osc(curve(0.4, (0, 300), (0.4, 90), kind="exp"), 0.4, "tri") * env(0.4, 0.01, 0.2) * 0.4
    return reverb(mix((sink, 0), (gl, 0.1)), 1.0, 0.5, 0.3, 2000)


@sound("hand_sign", "shadows", "Hand sign")
def _(v):
    clap = add(hp(noise(0.06), 1200) * env(0.06, 0.0005, 0.015), partials(0.08, [380, 900], [0.02, 0.01]) * 0.4)
    ink = sweep(noise(0.5, "pink"), (2000, 500), 3) * env(0.5, 0.05, 0.2) * 0.5
    return mix((clap, 0), (ink, 0.05))


@sound("ritual_start", "shadows", "A taming ritual begins")
def _(v):
    d = 3.0
    drone = (osc(55, d, "saw") + osc(55.6, d, "saw") + osc(82.5, d, "saw") * 0.5)
    drone = lp(drone, 500) * curve(d, (0, 0), (0.8, 1), (d, 0)) * 0.5
    gong = metal(2.5, 180, 0.8, 0.6) * 0.7
    whisper = formant(noise(d, "pink"), ["u", "a", "o"], q=9) * curve(d, (0, 0), (1.2, 1), (d, 0)) * 1.5
    return reverb(mix((drone, 0), (gong, 0), (whisper, 0.4)), 2.5, 0.85, 0.45, 3000)


@sound("ritual_tamed", "shadows", "Shikigami tamed")
def _(v):
    notes = [196.0, 293.66, 392.0]
    parts = [(bell(2.0, f, 0.8) * 0.5, i * 0.14) for i, f in enumerate(notes)]
    low = thump(1.0, 90, 40, 0.1, 0.5, 0.05) * 0.6
    return reverb(mix(*parts, (low, 0)), 2.2, 0.7, 0.4, 5000)


@sound("ritual_void", "shadows", "The ritual is void")
def _(v):
    d = 1.0
    crack = metal(0.8, 260, 0.3, 0.9) * 0.6
    fall = sweep(noise(d, "pink"), curve(d, (0, 1800), (d, 150), kind="exp"), 3) * curve(d, (0, 1), (d, 0)) * 1.2
    return reverb(mix((crack, 0), (fall, 0.05)), 1.2, 0.5, 0.3, 3000)


@sound("shiki_destroyed", "shadows", "Shikigami destroyed")
def _(v):
    d = 2.4
    tear = sweep(noise(d, "pink"), curve(d, (0, 2500), (d, 120), kind="exp"), 5) * curve(d, (0, 1), (d, 0)) * 1.5
    toll = bell(2.4, 98, 1.0) * 0.6
    sub = boom(2.0, 300, 0.6, 40, 1.0, 1.5) * 0.6
    return reverb(mix((tear, 0), (toll, 0.1), (sub, 0)), 2.4, 0.85, 0.45, 2500)


@sound("dog_growl", "shadows", "Divine Dog growls", 2)
def _(v):
    d = rnd(0.9, 1.2)
    f = rnd(85, 100)
    g = voice(d, f, f * 0.92, ["o", "u", "o"], 1.2, 5, rnd(18, 26), 0.1)
    return drive(g * curve(d, (0, 0), (0.15, 1), (d - 0.2, 0.9), (d, 0)), 3) * 0.7


@sound("dog_bite", "shadows", "Divine Dog bites", 2)
def _(v):
    snarl = drive(voice(0.25, rnd(260, 320), rnd(160, 200), ["a", "o"], 1.0, 5, 30, 0.1) * env(0.25, 0.005, 0.1), 3) * 0.6
    snap = add(partials(0.12, [rnd(800, 1000), 2000], [0.02, 0.01]), hp(noise(0.04), 2500) * env(0.04, 0.0005, 0.008))
    return mix((snarl, 0), (snap, 0.08))


@sound("totality_howl", "shadows", "Divine Dog: Totality howls")
def _(v):
    d = 3.0
    f = curve(d, (0, 260), (0.5, 420), (2.0, 400), (d, 300)) * (1 + 0.015 * osc(5, d))
    h = voice(d, 1, 1, ["u", "o", "u"], 0.4, 7, 5, 0.0)
    src = osc(f, d, "saw") + osc(f * 1.005, d, "saw") * 0.6 + noise(d, "pink") * 0.3
    h = formant(src, ["u", "o", "o", "u"], q=7) * curve(d, (0, 0), (0.3, 1), (d - 0.4, 0.8), (d, 0))
    body = voice(d, 110, 95, ["o", "u"], 0.8, 5) * curve(d, (0, 0), (0.3, 0.6), (d, 0)) * 0.4
    return reverb(drive(h, 1.6) * 0.8 + body, 2.6, 0.85, 0.45, 4000)


@sound("nue_cry", "shadows", "Nue cries", 2)
def _(v):
    d = rnd(0.7, 0.9)
    f = curve(d, (0, rnd(900, 1100)), (0.25, rnd(1500, 1700)), (d, rnd(700, 900)))
    src = osc(f, d, "saw") * 0.5 + noise(d, "pink") * 0.6
    c = formant(src, ["e", "i", "a"], q=6) * curve(d, (0, 0), (0.05, 1), (d, 0))
    return reverb(drive(c, 2.2) * 0.7, 1.4, 0.6, 0.35, 6000)


@sound("nue_wings", "shadows", "Wingbeats", 2)
def _(v):
    parts = [(sweep(noise(0.22, "pink"), (300, 900), 2) * env(0.22, 0.03, 0.08) * 1.2, k * 0.28) for k in range(2)]
    return mix(*parts)


@sound("nue_strike", "shadows", "Nue's lightning")
def _(v):
    d = 1.2
    crack = crackle(0.5, 400, 2000, 10000, 0.002) * env(0.5, 0.001, 0.2) * 1.2
    snap = hp(noise(0.08), 1500) * env(0.08, 0.0005, 0.02) * 1.5
    rumble = boom(d, 400, 0.5, 45, 0.8, 2.0) * 0.6
    return reverb(mix((snap, 0), (crack, 0.01), (rumble, 0.03)), 1.4, 0.6, 0.3, 6000)


@sound("toad_croak", "shadows", "Toad croaks", 2)
def _(v):
    d = rnd(0.5, 0.7)
    f = rnd(60, 75)
    src = osc(f, d, "square") + osc(f * 2.02, d, "saw") * 0.4
    pulse = 0.4 + 0.6 * (osc(rnd(22, 28), d) > -0.2)
    c = formant(src, ["o", "u"], q=6) * pulse * curve(d, (0, 0), (0.06, 1), (d, 0))
    return reverb(lp(c, 1200) * 1.2, 0.9, 0.4, 0.25, 2000)


@sound("tongue_lash", "shadows", "Tongue lashes out")
def _(v):
    w = whoosh(0.3, 400, 2500, 2, 0.35, "pink", 0.2) * 0.8
    slap = add(sweep(noise(0.15, "pink"), (1800, 500), 3) * env(0.15, 0.002, 0.05) * 2, thump(0.2, 180, 80, 0.02, 0.05, 0.3) * 0.5)
    return mix((w, 0), (slap, 0.22))


@sound("rabbit_squeak", "shadows", "Rabbits squeak", 3)
def _(v):
    parts = []
    for k in range(int(rnd(2, 4))):
        d = rnd(0.06, 0.1)
        f = curve(d, (0, rnd(2200, 2800)), (d, rnd(3000, 3600)))
        parts.append((osc(f, d, "tri") * env(d, 0.004, 0.03) * rnd(0.3, 0.6), k * rnd(0.05, 0.12)))
    patter = grains(0.4, 40, lambda: lp(noise(0.015), 1500) * env(0.015, 0.001, 0.005) * 0.4)
    return mix(*parts, (patter, 0))


@sound("mahoraga_roar", "shadows", "Mahoraga roars")
def _(v):
    d = 3.2
    g = voice(d, 62, 48, ["o", "a", "o", "u"], 1.4, 5, 9, 0.06)
    sub = boom(d, 250, 0.7, 34, 1.2, 2.0) * 0.6
    grind = sweep(noise(d, "brown"), curve(d, (0, 200), (1.0, 900), (d, 150)), 4) * curve(d, (0, 0), (0.4, 1), (d, 0)) * 1.4
    return reverb(drive(g * curve(d, (0, 0), (0.3, 1), (d - 0.6, 0.85), (d, 0)), 3) * 0.7 + sub + grind * 0.5, 2.6, 0.9, 0.4, 2500)


@sound("mahoraga_adapt", "shadows", "Mahoraga adapts")
def _(v):
    clanks = [(metal(0.6, rnd(180, 260), 0.4, 0.8) * 0.7, k * 0.16) for k in range(4)]
    lock = add(thump(0.5, 110, 45, 0.04, 0.2, 0.6), metal(1.4, 140, 0.9, 0.5) * 0.8)
    chime = (bell(2.0, 523.25, 0.9) * 0.35 + bell(2.0, 784.0, 0.9) * 0.25)
    return reverb(mix(*clanks, (lock, 0.7), (chime, 0.75)), 2.0, 0.75, 0.35, 5000)


@sound("mahoraga_slam", "shadows", "Ground slam")
def _(v):
    b = boom(2.0, 500, 0.7, 36, 1.4, 3.0)
    crack = crackle(0.6, 150, 600, 4000, 0.004) * env(0.6, 0.002, 0.25) * 0.8
    debris = grains(1.2, 30, lambda: lp(noise(0.05), rnd(400, 1500)) * env(0.05, 0.002, 0.02) * rnd(0.2, 0.5))
    return reverb(mix((b, 0), (crack, 0), (debris, 0.15)), 1.8, 0.7, 0.3, 3000)


@sound("mahoraga_step", "shadows", "Heavy footstep", 2)
def _(v):
    return add(thump(0.5, rnd(70, 85), 35, 0.05, 0.25, 0.3) * 0.9, lp(noise(0.12), 600) * env(0.12, 0.002, 0.05) * 0.4)


# ============================================================== Cursed Speech, Boogie Woogie, Blood Manipulation

def command(syllables, f0=150, dur=None, power=1.0):
    """A spoken command, built syllable by syllable (consonant burst + voiced vowel), doubled an octave down by the
    cursed energy riding on it, and thrown out with a long echo."""
    parts, t = [], 0.0
    for cons, vowels, d in syllables:
        if cons == "s":
            parts.append((hp(noise(0.09), 3500) * env(0.09, 0.01, 0.05) * 0.5, t))
            t += 0.06
        elif cons == "t":
            parts.append((hp(noise(0.03), 2500) * env(0.03, 0.001, 0.012) * 0.9, t))
            t += 0.02
        elif cons == "k":
            parts.append((bp(noise(0.04), 1500, 3500) * env(0.04, 0.001, 0.015) * 0.9, t))
            t += 0.03
        elif cons == "h":
            parts.append((bp(noise(0.08), 800, 3000) * env(0.08, 0.01, 0.04) * 0.4, t))
            t += 0.05
        f = curve(d, (0, f0 * 1.08), (d, f0 * 0.9))
        src = osc(f, d, "saw") + osc(f * 0.5, d, "saw") * 0.6 * power + noise(d, "pink") * 0.15
        v = formant(src, vowels, q=7) * curve(d, (0, 0), (0.03, 1), (d - 0.05, 0.8), (d, 0))
        parts.append((v, t))
        t += d * 0.95
    x = mix(*parts)
    sub = osc(curve(t + 0.3, (0, 60), (t + 0.3, 45)), t + 0.3) * env(t + 0.3, 0.02, 0.4) * 0.5 * power
    x = mix((drive(x, 1.5 + power), 0), (sub, 0))
    return reverb(echo(x, 0.16, 0.3, 3), 2.2, 0.8, 0.45, 4500)


SPEECH = {
    "stop": [("s", ["o"], 0.32)],
    "blast_away": [("t", ["a"], 0.22), ("", ["a", "e"], 0.34)],
    "come_here": [("k", ["u"], 0.2), ("h", ["i", "e"], 0.34)],
    "sleep": [("s", ["i"], 0.42)],
    "run_away": [("", ["u"], 0.2), ("", ["a", "e"], 0.34)],
    "plummet": [("t", ["u"], 0.18), ("t", ["e"], 0.24)],
    "crush": [("k", ["u"], 0.26), ("s", ["u"], 0.08)],
    "get_twisted": [("k", ["e"], 0.16), ("t", ["i"], 0.18), ("s", ["i", "e"], 0.22)],
    "explode": [("", ["e"], 0.14), ("k", ["o"], 0.32)],
    "die": [("t", ["a", "i"], 0.55)],
}
for _w, _syl in SPEECH.items():
    def _make(syl=_syl, w=_w):
        heavy = {"explode": 1.4, "die": 1.8, "get_twisted": 1.2, "crush": 1.2}.get(w, 0.9)
        return lambda v: command(syl, 140 if w != "die" else 110, power=heavy)
    sound("speech_" + _w, "speech", "Cursed Speech: \"" + _w.replace("_", " ").capitalize() + ".\"")(_make())


@sound("cough", "speech", "Coughing", 3)
def _(v):
    parts = []
    for k in range(int(rnd(2, 4))):
        d = rnd(0.12, 0.2)
        burst = bp(noise(d, "pink"), 300, 2500) * env(d, 0.004, d * 0.4) * rnd(0.6, 1.0)
        rasp = formant(osc(rnd(110, 150), d, "saw") * 0.4 + noise(d) * 0.6, ["a", "o"], q=4) * env(d, 0.004, d * 0.4) * 0.6
        parts.append((burst + rasp, k * rnd(0.22, 0.3)))
    return reverb(mix(*parts), 0.6, 0.3, 0.2, 3000)


@sound("clap", "boogie", "Clap", 3)
def _(v):
    crack = hp(noise(0.05), 1200) * env(0.05, 0.0003, 0.01) * 1.4
    body = bp(noise(0.12), 600, 2400) * env(0.12, 0.001, 0.03) * 0.8
    ring = osc(rnd(1700, 2100), 0.4) * env(0.4, 0.001, 0.15) * 0.15
    return reverb(mix((crack, 0), (body, 0), (ring, 0.005)), 1.2, 0.5, 0.3, 7000)


@sound("swap", "boogie", "Places swapped")
def _(v):
    d = 0.5
    zip_ = sweep(noise(d), curve(d, (0, 4000), (d, 600), kind="exp"), 6) * env(d, 0.002, 0.15) * 1.2
    pop = thump(0.25, 220, 90, 0.02, 0.08, 0.5) * 0.6
    shimmer = osc(curve(0.3, (0, 1500), (0.3, 2500)), 0.3) * env(0.3, 0.005, 0.1) * 0.15
    return mix((zip_, 0), (pop, 0), (shimmer, 0.02))


@sound("blood_compress", "blood", "Blood compresses")
def _(v):
    d = 0.7
    hiss = sweep(noise(d, "pink"), curve(d, (0, 300), (d, 3000), kind="exp"), 5) * curve(d, (0, 0.2), (d, 1)) * 1.2
    slosh = sweep(noise(d, "brown"), 200 + 150 * osc(9, d), 4) * curve(d, (0, 1), (d, 0.4)) * 1.4
    whine = osc(curve(d, (0, 300), (d, 1400), kind="exp"), d) * curve(d, (0, 0), (d, 0.35))
    return mix((hiss, 0), (slosh, 0), (whine, 0))


@sound("blood_pierce", "blood", "Piercing Blood")
def _(v):
    crack = hp(noise(0.06), 1500) * env(0.06, 0.0005, 0.02) * 1.5
    jet = sweep(noise(0.6), curve(0.6, (0, 5000), (0.6, 1200), kind="exp"), 3) * env(0.6, 0.002, 0.25) * 1.1
    wet = sweep(noise(0.3, "pink"), (1500, 400), 4) * env(0.3, 0.005, 0.1) * 0.8
    return reverb(mix((crack, 0), (jet, 0.005), (wet, 0.05)), 1.3, 0.5, 0.3, 6000)


@sound("supernova", "blood", "Supernova")
def _(v):
    pops = [(sweep(noise(0.2, "pink"), (rnd(1200, 2400), 300), 4) * env(0.2, 0.002, 0.06) * rnd(0.6, 1), rnd(0, 0.12)) for _ in range(9)]
    boom_ = thump(0.6, 160, 50, 0.04, 0.2, 0.4) * 0.8
    return reverb(mix(*pops, (boom_, 0)), 1.4, 0.6, 0.35, 4000)


@sound("red_scale", "blood", "Flowing Red Scale")
def _(v):
    beats = [(thump(0.3, 70, 40, 0.02, 0.1, 0.2) * 0.9, k * 0.22) for k in range(5)]
    rush = sweep(noise(1.4, "pink"), curve(1.4, (0, 200), (1.4, 1500), kind="exp"), 3) * curve(1.4, (0, 0), (0.8, 1), (1.4, 0)) * 0.9
    return reverb(mix(*beats, (rush, 0.1)), 1.5, 0.6, 0.3, 3000)


# ============================================================== Cursed Spirit Manipulation

@sound("spirit_absorb", "spirit", "A curse is drawn in")
def _(v):
    d = 1.0
    suck = sweep(noise(d, "pink"), curve(d, (0, 3000), (d, 250), kind="exp"), 4) * curve(d, (0, 0.2), (0.8, 1), (d, 0)) * 1.4
    moan = voice(d, 180, 70, ["o", "u"], 0.8, 5, 6, 0.05) * curve(d, (0, 0), (0.3, 0.6), (d, 0)) * 0.5
    squeeze = grains(d, 20, lambda: osc(curve(0.05, (0, rnd(200, 400)), (0.05, rnd(80, 150))), 0.05) * env(0.05, 0.002, 0.02) * 0.3)
    return reverb(mix((suck, 0), (drive(moan, 2), 0), (squeeze, 0.2)), 1.2, 0.6, 0.3, 3000)


@sound("spirit_swallow", "spirit", "Swallowing a curse")
def _(v):
    gulp = sweep(noise(0.35, "brown"), (900, 200), 5) * env(0.35, 0.01, 0.12) * 2
    thud = thump(0.3, 120, 50, 0.03, 0.1, 0.2) * 0.6
    retch = formant(osc(110, 0.4, "saw") + noise(0.4) * 0.5, ["o", "a"], q=4) * env(0.4, 0.02, 0.15) * 0.4
    return reverb(mix((gulp, 0), (thud, 0.05), (retch, 0.25)), 0.8, 0.4, 0.2, 2500)


@sound("spirit_release", "spirit", "A curse is released")
def _(v):
    d = 1.3
    tear = sweep(noise(d, "pink"), curve(d, (0, 150), (0.4, 1800), (d, 300)), 4) * curve(d, (0, 0), (0.25, 1), (d, 0)) * 1.4
    growl = voice(d, 70, 90, ["u", "o", "a"], 1.2, 5, 14, 0.08) * curve(d, (0, 0), (0.4, 0.8), (d, 0)) * 0.6
    sub = thump(0.9, 70, 30, 0.1, 0.35, 0.1) * 0.6
    return reverb(mix((tear, 0), (drive(growl, 2.5), 0.2), (sub, 0.1)), 1.6, 0.7, 0.35, 2500)


@sound("uzumaki_charge", "spirit", "Curses spiral together")
def _(v):
    d = 1.6
    swirl = sweep(noise(d, "pink"), 400 + 1200 * (0.5 + 0.5 * osc(curve(d, (0, 2), (d, 9)), d)), 5) * curve(d, (0, 0.2), (d, 1)) * 1.2
    voices = sum(voice(d, rnd(80, 200), rnd(60, 160), ["a", "o", "u", "i"], 0.8, 5, rnd(4, 9), 0.06) * rnd(0.15, 0.3) for _ in range(5))
    drone = osc(curve(d, (0, 40), (d, 70)), d, "saw") * curve(d, (0, 0), (d, 0.6))
    return reverb(mix((swirl, 0), (drive(voices, 2) * curve(d, (0, 0.2), (d, 1)), 0), (lp(drone, 400), 0)), 1.8, 0.7, 0.35, 3000)


@sound("uzumaki_fire", "spirit", "Maximum: Uzumaki")
def _(v):
    b = boom(3.0, 500, 0.75, 32, 1.5, 3.0)
    roar = sweep(noise(2.4), curve(2.4, (0, 4000), (2.4, 300), kind="exp"), 3) * env(2.4, 0.005, 1.0) * 1.4
    shriek = voice(2.0, 400, 120, ["a", "o", "u"], 1.0, 4, 8, 0.1) * env(2.0, 0.01, 0.8) * 0.4
    return reverb(mix((b, 0), (roar, 0), (drive(shriek, 2.5), 0.05)), 2.6, 0.85, 0.4, 4000)


# ============================================================== Idle Transfiguration

@sound("soul_touch", "transfig", "A soul is touched")
def _(v):
    d = 0.8
    squelch = sweep(noise(d, "pink"), 300 + 600 * osc(curve(d, (0, 4), (d, 12)), d), 6) * env(d, 0.01, 0.3) * 1.8
    warp = osc(curve(d, (0, 180), (0.3, 520), (d, 90)), d, "tri") * env(d, 0.01, 0.35) * 0.4
    return reverb(mix((squelch, 0), (warp, 0.02)), 1.0, 0.5, 0.3, 3000)


@sound("soul_heal", "transfig", "A body reshapes itself")
def _(v):
    d = 1.2
    knit = grains(d, 30, lambda: sweep(noise(0.06, "pink"), (rnd(400, 900), rnd(1200, 2000)), 4) * env(0.06, 0.005, 0.02) * 0.6)
    tone = (osc(curve(d, (0, 220), (d, 330)), d, "tri") * 0.3 + osc(curve(d, (0, 330), (d, 495)), d) * 0.2) * curve(d, (0, 0), (0.3, 1), (d, 0))
    return reverb(mix((knit, 0), (tone, 0)), 1.4, 0.6, 0.35, 5000)


@sound("body_repel", "transfig", "Spikes burst from a body")
def _(v):
    stabs = [(sweep(noise(0.15, "pink"), (2500, 600), 4) * env(0.15, 0.002, 0.05) * rnd(0.7, 1.1), k * rnd(0.01, 0.03)) for k in range(8)]
    wet = sweep(noise(0.5, "pink"), (900, 200), 3) * env(0.5, 0.01, 0.2) * 0.8
    return reverb(mix(*stabs, (wet, 0.04), (thump(0.4, 120, 50, 0.03, 0.15, 0.3) * 0.6, 0)), 1.0, 0.5, 0.3, 3500)


@sound("reshape", "transfig", "A body is reshaped")
def _(v):
    d = 1.4
    churn = sweep(noise(d, "brown"), 200 + 500 * (0.5 + 0.5 * osc(curve(d, (0, 3), (d, 14)), d)), 5) * curve(d, (0, 0), (0.2, 1), (d, 0)) * 1.8
    groan = voice(d, 160, 60, ["a", "o", "u"], 0.9, 5, 9, 0.08) * curve(d, (0, 0), (0.3, 0.7), (d, 0)) * 0.5
    pops = grains(d, 18, lambda: osc(curve(0.05, (0, rnd(150, 300)), (0.05, rnd(500, 900))), 0.05) * env(0.05, 0.001, 0.02) * 0.4)
    return reverb(mix((churn, 0), (drive(groan, 2.5), 0.1), (pops, 0.2)), 1.5, 0.7, 0.35, 2500)


# ============================================================== Projection Sorcery

@sound("proj_dash", "projection", "Projection dash")
def _(v):
    clicks = [(partials(0.03, [rnd(2500, 3500)], [0.006]) * 0.5, k * 0.0417) for k in range(8)]   # 24 fps shutter ticks
    w = whoosh(0.45, 600, 5000, 1.5, 0.3, "white", 0.2) * 0.9
    return reverb(mix(*clicks, (w, 0.02)), 0.9, 0.4, 0.25, 7000)


@sound("frame_freeze", "projection", "Frozen in a frame")
def _(v):
    snap = add(hp(noise(0.05), 2500) * env(0.05, 0.0005, 0.01) * 1.3, partials(0.5, [1760, 2640, 3520], [0.2, 0.12, 0.08]) * 0.35)
    shutter = partials(0.4, [220], [0.15]) * gate(osc(1, 0.4), 24, 0.5) * 0.4
    return reverb(mix((snap, 0), (shutter, 0.02)), 1.0, 0.45, 0.3, 7000)


# ============================================================== Disaster Flames

@sound("ember_swarm", "flames", "Ember insects take flight")
def _(v):
    d = 1.2
    buzz = sweep(osc(curve(d, (0, 180), (d, 240)), d, "saw") * 0.4 + noise(d) * 0.3, 1200 + 300 * osc(21, d), 4) * curve(d, (0, 0), (0.1, 1), (d, 0))
    crackle_ = crackle(d, 80, 1500, 7000) * curve(d, (0, 0.2), (d, 0.6)) * 0.5
    return mix((buzz, 0), (crackle_, 0))


@sound("ember_pop", "flames", "An ember insect bursts", 2)
def _(v):
    return mix((thump(0.3, 200, 70, 0.02, 0.08, 0.5) * 0.7, 0), (crackle(0.4, 200, 1500, 8000) * env(0.4, 0.002, 0.15) * 0.8, 0))


@sound("eruption_rumble", "flames", "The ground rumbles")
def _(v):
    d = 1.0
    return sweep(noise(d, "brown"), curve(d, (0, 80), (d, 300)), kind="lp") * curve(d, (0, 0), (d, 1)) * 2.5 + osc(curve(d, (0, 30), (d, 45)), d) * curve(d, (0, 0), (d, 0.6))


@sound("eruption", "flames", "Eruption")
def _(v):
    b = boom(2.4, 600, 0.65, 40, 1.2, 3.0)
    hiss = sweep(noise(2.0), curve(2.0, (0, 3000), (2.0, 800), kind="exp"), 2) * env(2.0, 0.01, 0.8) * 0.8
    return reverb(mix((b, 0), (hiss, 0.02), (crackle(2.0, 150, 1500, 7000) * env(2.0, 0.01, 1.0) * 0.6, 0.05)), 1.6, 0.6, 0.3, 4000)


@sound("flame_wave", "flames", "A wave of fire")
def _(v):
    d = 1.3
    roar = sweep(noise(d, "pink"), curve(d, (0, 400), (0.2, 2500), (d, 700)), 1.5) * env(d, 0.03, 0.6) * 1.4
    return reverb(mix((roar, 0), (crackle(d, 120, 1500, 8000) * env(d, 0.02, 0.6) * 0.6, 0)), 1.2, 0.5, 0.3, 5000)


@sound("meteor_fall", "flames", "Something huge falls")
def _(v):
    d = 2.4
    rush = sweep(noise(d, "pink"), curve(d, (0, 300), (d, 2200), kind="exp"), 1.5) * curve(d, (0, 0), (d, 1)) * 1.5
    drone = osc(curve(d, (0, 60), (d, 40)), d, "saw") * curve(d, (0, 0), (d, 0.5))
    return mix((rush, 0), (lp(drone, 300), 0))


@sound("meteor_impact", "flames", "Maximum: Meteor")
def _(v):
    b = boom(4.0, 400, 0.85, 28, 1.6, 3.5)
    roar = sweep(noise(3.0), curve(3.0, (0, 2500), (3.0, 200), kind="exp"), 2) * env(3.0, 0.005, 1.4) * 1.2
    return reverb(mix((b, 0), (roar, 0.01), (crackle(3.0, 150, 1200, 6000) * env(3.0, 0.01, 1.5) * 0.7, 0.1)), 3.0, 0.9, 0.4, 3000)


# ============================================================== Ice Formation

@sound("frost_wave", "ice", "A wave of frost")
def _(v):
    d = 1.4
    wind = sweep(noise(d), curve(d, (0, 2000), (0.3, 6000), (d, 3000)), 3) * env(d, 0.05, 0.6) * 0.9
    chimes = grains(d, 25, lambda: partials(0.4, [rnd(3000, 6000)], [0.12]) * 0.12)
    crunch = grains(d * 0.6, 40, lambda: hp(noise(0.02), 3000) * env(0.02, 0.001, 0.006) * 0.4)
    return reverb(mix((wind, 0), (chimes, 0.05), (crunch, 0.1)), 1.6, 0.6, 0.35, 8000)


@sound("ice_spike", "ice", "Ice spike", 3)
def _(v):
    crack = add(hp(noise(0.08), 2000) * env(0.08, 0.0005, 0.02) * 1.2, partials(0.6, [rnd(1800, 2400), rnd(3200, 4000)], [0.15, 0.1]) * 0.3)
    thud = thump(0.3, rnd(140, 180), 70, 0.02, 0.08, 0.3) * 0.5
    return reverb(mix((crack, 0), (thud, 0)), 0.9, 0.4, 0.25, 7000)


@sound("encase", "ice", "Encased in ice")
def _(v):
    d = 1.0
    freeze = sweep(noise(d), curve(d, (0, 1500), (d, 7000), kind="exp"), 4) * curve(d, (0, 0.3), (0.6, 1), (d, 0)) * 0.9
    lock = add(hp(noise(0.06), 1500) * env(0.06, 0.0005, 0.02) * 1.3, partials(1.2, [880, 1320, 1975], [0.4, 0.3, 0.2]) * 0.3)
    return reverb(mix((freeze, 0), (lock, 0.6)), 1.4, 0.6, 0.35, 8000)


# ============================================================== Domain Expansion

@sound("domain_cast", "domain", "A hand sign gathers power")
def _(v):
    d = 2.2
    f = curve(d, (0, 55), (d, 82))
    drone = (osc(f, d, "saw") + osc(f * 1.5, d, "saw") * 0.5 + osc(f * 2.01, d, "saw") * 0.3)
    choir = formant(drone + 0.2 * noise(d, "pink"), ["u", "o", "ah"]) * curve(d, (0, 0), (1.6, 1), (d, 1.2))
    shimmer = np.zeros(n(d))
    for k in range(10):
        shimmer += osc(rnd(1500, 5000) * curve(d, (0, 0.9), (d, 1.05)), d) * rnd(0.2, 1)
    shimmer *= curve(d, (0, 0), (d, 1)) ** 2
    sub = osc(curve(d, (0, 30), (d, 45)), d) * curve(d, (0, 0), (d, 0.8))
    return reverb(mix((choir * 0.9, 0), (shimmer * 0.12, 0), (sub, 0)), 2.0, 0.8, 0.35, 5000)


@sound("domain_expand", "domain", "Domain Expansion")
def _(v):
    b = boom(4.0, 500, 0.9, 32, 1.6, 2.5)
    toll = bell(4.0, 98, 1.6) * 0.8 + bell(4.0, 147, 1.2) * 0.4
    close = whoosh(1.0, 3000, 200, 1.4, 0.8, "pink", 0.4) * 1.2
    swell = reverse(whoosh(0.8, 200, 4000, 1.5, 0.9, "white", 0.3)) * 0.8
    return reverb(mix((swell, 0), (b, 0.75), (toll, 0.75), (close, 0.7)), 3.5, 1.0, 0.45, 4000)


@sound("domain_shatter", "domain", "A domain shatters")
def _(v):
    shards = grains(1.4, 70, lambda: hp(noise(0.06), rnd(2500, 6000)) * env(0.06, 0.0005, 0.02) * rnd(0.4, 1.2))
    rings = mix(*[(metal(1.2, rnd(1800, 4200), 0.8, 1.2) * 0.25, rnd(0, 0.4)) for _ in range(6)])
    b = boom(2.5, 700, 0.6, 40, 1.0, 2.5)
    return reverb(mix((b, 0), (shards, 0.02), (rings, 0.03)), 2.4, 0.9, 0.35, 6000)


@sound("barrier_hit", "domain", "The barrier is struck", 2)
def _(v):
    t = thump(0.5, rnd(110, 150), 45, 0.06, 0.25, 0.5)
    glass = hp(noise(0.08), 3000) * env(0.08, 0.0005, 0.03) * 0.6
    ring = metal(0.8, rnd(600, 900), 0.6, 0.6) * 0.3
    return reverb(mix((t, 0), (glass, 0), (ring, 0.01)), 1.0, 0.6, 0.3, 5000)


@sound("simple_domain", "domain", "A Simple Domain is raised")
def _(v):
    ring = metal(1.6, 1320, 1.2, 0.9) * 0.6 + bell(1.6, 660, 0.8) * 0.4
    sw = whoosh(0.5, 300, 2400, 1.6, 0.4, "pink", 0.3) * 0.6
    return reverb(mix((sw, 0), (ring, 0.08)), 1.6, 0.6, 0.3, 6000)


@sound("simple_cut", "domain", "Simple Domain cuts", 3)
def _(v):
    sw = whoosh(0.18, 6000, 1200, 2.0, 0.3, "white", 0.15) * 1.2
    slice_ = hp(noise(0.05), 4000) * env(0.05, 0.0005, 0.015)
    ting = metal(0.4, rnd(2400, 3200), 0.4, 1.0) * 0.3
    return reverb(mix((sw, 0), (slice_, 0.08), (ting, 0.08)), 0.8, 0.5, 0.2, 7000)


# ============================================================== Reverse Cursed Technique

@sound("rct_start", "rct", "Reverse Cursed Technique")
def _(v):
    d = 1.6
    # a dark tone turned inside out into a bright one: falling low sweep crossing a rising shimmer
    low = osc(curve(d, (0, 140), (0.6, 70), (d, 60)), d, "saw") * curve(d, (0, 0.8), (0.7, 0.2), (d, 0))
    low = lp(low, 900)
    shimmer = np.zeros(n(d))
    for k in range(9):
        shimmer += osc(rnd(700, 2600) * curve(d, (0, 0.6), (0.7, 1.0), (d, 1.04)), d) * rnd(0.3, 1)
    shimmer *= curve(d, (0, 0), (0.6, 0.2), (1.0, 1), (d, 0))
    chime = bell(1.4, 880, 1.2) * 0.4 + bell(1.4, 1320, 0.9) * 0.25
    return reverb(mix((low, 0), (shimmer * 0.14, 0), (chime, 0.55)), 2.0, 0.8, 0.4, 7000)


@sound("rct_hum", "rct", "Positive energy hums", 2)
def _(v):
    d = 1.6
    f = rnd(330, 360)
    tone = (osc(f, d) + osc(f * 1.5, d) * 0.5 + osc(f * 2.003, d) * 0.3) * curve(d, (0, 0), (0.4, 1), (1.2, 1), (d, 0))
    air = sweep(noise(d, "pink"), curve(d, (0, 1500), (d, 3000)), 3) * 0.15 * curve(d, (0, 0), (0.8, 1), (d, 0))
    return reverb(mix((tone * 0.35, 0), (air, 0)), 1.6, 0.6, 0.4, 6000)


@sound("rct_awaken", "rct", "Reverse Cursed Technique awakens")
def _(v):
    d = 3.2
    choir = formant(osc(220, d, "saw") + osc(330, d, "saw") * 0.6 + osc(440.5, d, "saw") * 0.4 + 0.15 * noise(d, "pink"), ["o", "ah", "ah"]) * curve(d, (0, 0), (0.5, 1), (2.2, 0.8), (d, 0))
    bells = mix(*[(bell(2.6, f, 1.4) * 0.35, t) for f, t in ((523.25, 0.1), (659.25, 0.25), (783.99, 0.4), (1046.5, 0.6))])
    rise = whoosh(1.0, 300, 6000, 1.5, 0.85, "white", 0.3) * 0.6
    sub = thump(1.2, 90, 40, 0.1, 0.5, 0.2)
    return reverb(mix((rise, 0), (sub, 0.9), (choir * 0.5, 0.9), (bells, 1.0)), 3.0, 1.0, 0.45, 7000)


@sound("rct_burn", "rct", "Positive energy burns a curse", 2)
def _(v):
    d = 0.7
    sizzle = hp(noise(d), 2500) * env(d, 0.01, 0.4) * 0.6
    hiss = sweep(noise(d), curve(d, (0, 5000), (d, 2000), kind="exp"), 2) * env(d, 0.01, 0.3) * 0.5
    tone = osc(rnd(1100, 1400), d) * env(d, 0.005, 0.25) * 0.2
    return reverb(mix((sizzle, 0), (hiss, 0), (tone, 0)), 0.8, 0.4, 0.25, 8000)


# ============================================================== Cursed sites

@sound("seal_break", "sites", "A seal tears")
def _(v):
    tear = sweep(noise(0.6), curve(0.6, (0, 1200), (0.6, 5000)), 2) * env(0.6, 0.005, 0.25) * 0.8
    crack = mix(*[(hp(noise(0.03), 2500) * env(0.03, 0.0003, 0.01) * 1.3, t) for t in (0, 0.07, 0.15)])
    b = boom(2.6, 400, 0.8, 34, 1.4, 2.5)
    groan = formant(osc(curve(2.0, (0, 70), (2.0, 48)), 2.0, "saw") + 0.3 * noise(2.0, "pink"), ["o", "u"]) * curve(2.0, (0, 0), (0.4, 1), (2.0, 0)) * 0.6
    return reverb(mix((tear, 0), (crack, 0.05), (b, 0.1), (groan, 0.25)), 2.4, 0.9, 0.4, 3500)


@sound("offering", "sites", "An offering is revealed")
def _(v):
    notes = [392.0, 523.25, 659.25, 783.99]
    parts = [(bell(2.2, f, 1.2) * 0.45, i * 0.12) for i, f in enumerate(notes)]
    sparkle = grains(1.4, 30, lambda: partials(0.2, [rnd(2500, 6000)], [0.06]) * 0.2)
    return reverb(mix(*parts, (sparkle, 0.3)), 2.2, 0.8, 0.4, 7000)


@sound("site_ambience", "sites", "Something whispers nearby", 3)
def _(v):
    """Heard near a sealed site: a low unsteady drone, breath-like whispers that never quite form words, a creak."""
    d = 7.0
    f = curve(d, (0, [41, 37, 46][v]), (d * 0.5, [44, 35, 43][v]), (d, [40, 38, 45][v]))
    drone = lp(osc(f, d, "saw") + osc(f * 1.5, d, "saw") * 0.4 + 0.5 * noise(d, "brown"), 220)
    drone = drone * curve(d, (0, 0), (2.0, 1), (d - 2.0, 1), (d, 0)) * (0.75 + 0.25 * osc(0.23, d))
    def whisper():
        w = rnd(0.5, 1.2)
        vow = [["i", "a"], ["u", "e"], ["a", "i", "u"], ["e", "o"]][int(rnd(0, 3.99))]
        x = formant(bp(noise(w), 900, 5000), vow) * env(w, 0.15, 0.35) * 0.9
        return pitch(x, rnd(0.85, 1.15))
    whispers = grains(d - 1.0, [1.1, 1.6, 0.9][v], whisper)
    creak = mix(*[(lp(osc(curve(0.5, (0, rnd(180, 260)), (0.5, rnd(120, 160))), 0.5, "saw"), 1200) * env(0.5, 0.05, 0.25) * 0.25, t)
                  for t in [(2.3,), (4.1, 5.0), (3.2,)][v]])
    return reverb(mix((drone, 0, 0.8), (whispers, 0.6, 0.35), (creak, 0, 1.0)), 3.0, 0.9, 0.45, 2500)


# ============================================================== Puppet Manipulation

def _servo(d, f0, f1, amp=0.3):
    """An electric servo: a whining motor tone with gear chatter."""
    f = curve(d, (0, f0), (d, f1))
    whine = (osc(f, d, "saw") * 0.4 + osc(f * 2.01, d) * 0.3) * curve(d, (0, 0), (0.05, 1), (d - 0.08, 1), (d, 0))
    chatter = gate(bp(noise(d), 1500, 5000), 38, 0.3) * 0.25 * curve(d, (0, 0), (0.05, 1), (d, 0.3))
    return lp(whine + chatter, 6000) * amp


def _clicks(d, rate=14, lo=900, hi=3500):
    return grains(d, rate, lambda: bp(noise(0.02), lo, hi) * env(0.02, 0.0005, 0.006) * rnd(0.4, 1))


@sound("puppet_deploy", "puppet", "A puppet unfolds")
def _(v):
    d = 0.9
    creak = sweep(lp(osc(curve(d, (0, 180), (0.5, 260), (d, 140)), d, "saw"), 1800), curve(d, (0, 500), (d, 1400)), 4) * env(d, 0.05, 0.35) * 0.4
    joints = _clicks(d, 22)
    hum = osc(curve(d, (0, 220), (d, 330)), d) * curve(d, (0, 0), (0.6, 0.3), (d, 0)) * 0.3
    wood = thump(0.3, 220, 90, 0.03, 0.1, 0.6) * 0.6
    return reverb(mix((creak, 0), (joints, 0), (hum, 0.1), (wood, 0.65)), 0.8, 0.4, 0.2, 5000)


@sound("puppet_slash", "puppet", "Puppet blade cuts", 2)
def _(v):
    sw = whoosh(0.28, 900, 5000, 1.6, 0.5, "white", 0.2) * 0.8
    ring = metal(0.4, [2400, 2800][v], 0.12, 1.2) * 0.25
    return mix((sw, 0), (ring, 0.1))


@sound("puppet_shot", "puppet", "Puppet fires", 2)
def _(v):
    d = 0.5
    zap = sweep(noise(d), curve(d, (0, 6000), (d, 900), kind="exp"), 3) * env(d, 0.002, 0.12) * 0.8
    tone = osc(curve(d, (0, [880, 990][v]), (d, 300), kind="exp"), d, "square") * env(d, 0.002, 0.08) * 0.25
    pop = thump(0.2, 300, 90, 0.02, 0.06, 0.5) * 0.5
    return reverb(mix((zap, 0), (lp(tone, 4000), 0), (pop, 0)), 0.5, 0.3, 0.15, 6000)


@sound("puppet_break", "puppet", "A puppet breaks")
def _(v):
    crunch = grains(0.4, 70, lambda: lp(noise(0.03), rnd(900, 3000)) * env(0.03, 0.001, 0.01), None)
    snap = thump(0.3, 260, 80, 0.02, 0.08, 1.0) * 0.8
    fizz = sweep(noise(0.8), curve(0.8, (0, 4000), (0.8, 600), kind="exp"), 2) * env(0.8, 0.01, 0.3) * 0.3
    clatter = grains(0.8, 10, lambda: metal(0.15, rnd(1200, 2600), 0.05, 0.8) * 0.2)
    return reverb(mix((snap, 0), (crunch, 0), (fizz, 0.05), (clatter, 0.15)), 0.9, 0.5, 0.2, 5000)


@sound("cannon_charge", "puppet", "Cursed energy gathers")
def _(v):
    d = 1.3
    f = curve(d, (0, 90), (d, 700), kind="exp")
    tone = (osc(f, d, "saw") * 0.4 + osc(f * 1.5, d) * 0.4) * curve(d, (0, 0), (d * 0.9, 1), (d, 0.6))
    hiss = sweep(noise(d, "pink"), curve(d, (0, 400), (d, 6000), kind="exp"), 3) * curve(d, (0, 0), (d, 0.5))
    crackle_ = crackle(d, 50, 2500, 9000) * curve(d, (0, 0), (d, 0.6))
    return reverb(mix((lp(tone, 5000), 0), (hiss, 0), (crackle_, 0)), 1.0, 0.4, 0.2, 7000)


@sound("cannon_fire", "puppet", "Cursed Cannon fires")
def _(v):
    d = 1.4
    blast = boom(1.4, 1800, 0.5, 60, 0.7, 2.2) * 0.9
    beam = sweep(noise(d), curve(d, (0, 7000), (d, 1200), kind="exp"), 2.5) * env(d, 0.003, 0.5) * 0.7
    tone = osc(curve(d, (0, 520), (d, 180), kind="exp"), d, "saw") * env(d, 0.004, 0.4) * 0.3
    return reverb(mix((blast, 0), (beam, 0), (lp(tone, 4000), 0)), 1.6, 0.6, 0.3, 6000)


@sound("mech_assemble", "puppet", "A mech assembles")
def _(v):
    d = 2.4
    clanks = mix(*[(metal(0.5, rnd(300, 700), 0.2, 0.8) * 0.5, t) for t in (0.1, 0.35, 0.55, 0.8, 1.0, 1.15, 1.3)])
    servo = _servo(1.6, 120, 420, 0.35)
    hiss = whoosh(0.8, 3000, 800, 1.2, 0.3, "white", 0.3) * 0.5
    core = (osc(curve(1.2, (0, 60), (1.2, 110)), 1.2, "saw") * 0.5 + osc(curve(1.2, (0, 120), (1.2, 220)), 1.2) * 0.4) * curve(1.2, (0, 0), (0.6, 1), (1.2, 0))
    slam = boom(1.2, 700, 0.5, 45, 1.0, 2.0) * 0.8
    return reverb(mix((clanks, 0), (servo, 0.2), (hiss, 1.4), (lp(core, 2000), 1.0), (slam, 2.0), dur=d + 1.0), 1.8, 0.7, 0.3, 4000)


@sound("mech_step", "puppet", "Heavy footstep", 3)
def _(v):
    d = 0.9
    thud = thump(d, [120, 105, 135][v], 32, 0.06, 0.35, 0.3)
    clank = metal(0.4, [420, 380, 460][v], 0.12, 0.6) * 0.3
    servo = _servo(0.3, [300, 280, 320][v], [200, 190, 220][v], 0.18)
    grit = lp(noise(0.3, "pink"), 1200) * env(0.3, 0.003, 0.1) * 0.4
    return reverb(mix((np.tanh(thud * 1.8), 0), (clank, 0.02), (servo, 0), (grit, 0.01)), 0.9, 0.5, 0.2, 3000)


@sound("mech_punch", "puppet", "Hammer Fist")
def _(v):
    wind = _servo(0.45, 200, 520, 0.3)
    piston = mix((hp(noise(0.25), 2000) * env(0.25, 0.002, 0.08) * 0.9, 0), (metal(0.6, 260, 0.25, 0.9) * 0.6, 0))
    hit = boom(1.4, 900, 0.45, 50, 1.0, 2.5)
    return reverb(mix((wind, 0), (piston, 0.42), (hit, 0.45)), 1.4, 0.6, 0.25, 4000)


@sound("mech_stomp", "puppet", "The ground shakes")
def _(v):
    lift = _servo(0.5, 260, 180, 0.25)
    hit = boom(2.2, 500, 0.8, 38, 1.3, 2.8)
    debris = grains(1.4, 20, lambda: lp(noise(0.05), rnd(800, 2400)) * env(0.05, 0.001, 0.02) * rnd(0.2, 0.6))
    return reverb(mix((lift, 0), (hit, 0.5), (debris, 0.6)), 2.0, 0.7, 0.3, 3000)


@sound("mech_cannon", "puppet", "Main Cannon fires")
def _(v):
    d = 2.6
    blast = boom(2.4, 1400, 0.9, 40, 1.4, 3.0)
    beam = sweep(noise(d), curve(d, (0, 8000), (d, 700), kind="exp"), 2) * env(d, 0.003, 0.9) * 0.8
    tone = (osc(curve(d, (0, 300), (d, 70), kind="exp"), d, "saw") * 0.5) * env(d, 0.004, 0.8)
    return reverb(mix((blast, 0), (beam, 0), (lp(tone, 3000), 0)), 2.6, 0.9, 0.35, 5000)


@sound("mech_shutdown", "puppet", "A mech powers down")
def _(v):
    d = 2.0
    wind = (osc(curve(d, (0, 240), (d, 40), kind="exp"), d, "saw") * 0.4 + osc(curve(d, (0, 480), (d, 80), kind="exp"), d) * 0.3) * curve(d, (0, 1), (d, 0))
    hiss = whoosh(1.2, 4000, 800, 1.3, 0.2, "white", 0.4) * 0.5
    clank = mix(*[(metal(0.6, rnd(250, 500), 0.25, 0.7) * 0.4, t) for t in (0.9, 1.3, 1.6)])
    return reverb(mix((lp(wind, 3000), 0), (hiss, 0.1), (clank, 0)), 1.8, 0.7, 0.3, 3500)


@sound("mech_wreck", "puppet", "A mech is wrecked")
def _(v):
    d = 3.0
    blast = boom(3.0, 1600, 1.1, 36, 1.5, 3.2)
    shrapnel = grains(2.0, 30, lambda: metal(0.3, rnd(600, 3000), 0.08, 1.0) * rnd(0.1, 0.4))
    core = sweep(noise(1.5), curve(1.5, (0, 9000), (1.5, 400), kind="exp"), 2) * env(1.5, 0.002, 0.6) * 0.6
    return reverb(mix((blast, 0), (shrapnel, 0.1), (core, 0)), 3.0, 0.9, 0.4, 4000)


# ============================================================== Hakari: Idle Death Gamble

@sound("rough_hit", "gamble", "A rough-energy blow lands", 3)
def _(v):
    body = thump(0.4, rnd(150, 180), 45, 0.05, 0.12, 0.5)
    grit = crackle(0.35, 260, 900, 6000, 0.002) * env(0.35, 0.002, 0.09) * 1.1   # coarse, sandpapery energy
    rasp = bp(noise(0.25, "pink"), 300, 1800) * env(0.25, 0.003, 0.05) * 0.6
    return mix((body, 0), (grit, 0.005), (rasp, 0))


@sound("shutter_slam", "gamble", "Shutters slam shut")
def _(v):
    roll = gate(bp(noise(0.45), 500, 3500), 70, 0.6) * curve(0.45, (0, 0.2), (0.8, 1.0), (1, 0.6)) * 0.7   # rattling slats
    clang = metal(1.2, 210, 0.5, 0.8) * 0.9 + metal(1.2, 330, 0.4, 0.6) * 0.5
    slam = thump(0.6, 120, 38, 0.04, 0.18, 0.6) * 1.2
    return reverb(mix((roll, 0), (slam, 0.42), (clang, 0.42)), 1.0, 0.3, 0.2)


@sound("ball_rush", "gamble", "A spray of steel balls")
def _(v):
    fire = whoosh(0.3, 600, 4000, 1.5, 0.4, "white", 0.2) * 0.7
    pings = grains(0.9, 45, lambda: metal(0.18, rnd(2400, 4200), 0.07, 1.2) * rnd(0.15, 0.4))
    return mix((fire, 0), (pings, 0.05))


@sound("reel_spin", "gamble", "The reels spin")
def _(v):
    d = 3.4
    ticks = np.zeros(n(d))
    t, gap = 0.0, 0.035
    while t < d - 0.05:   # a rapid ratchet that holds its pace
        k = metal(0.03, rnd(2600, 3200), 0.01, 0.6) * 0.3
        a = n(t)
        ticks[a:a + len(k)] += k[:len(ticks) - a]
        t += gap * rnd(0.9, 1.1)
    hum = osc(curve(d, (0, 90), (0.2, 140), (1, 150)), d, "saw") * 0.08
    hum = lp(hum, 900) * curve(d, (0, 0), (0.1, 1), (0.9, 1), (1, 0))
    chime = mix(*[(bell(0.5, f, 0.3) * 0.12, 0.15 + i * 0.11) for i, f in enumerate([880, 1108, 1318, 1760])])
    return mix((ticks, 0), (hum, 0), (chime, 0))


@sound("reel_stop", "gamble", "A reel stops", 3)
def _(v):
    clunk = thump(0.25, 220, 90, 0.02, 0.06, 0.8) * 0.8
    ding = bell(0.6, [1046.5, 1174.7, 1318.5][v], 0.35) * 0.45
    return mix((clunk, 0), (ding, 0.01))


@sound("reach", "gamble", "Reach!")
def _(v):
    notes = [523.25, 659.25, 783.99, 1046.5, 1318.5, 1568.0]
    run = mix(*[(add(fade(osc(f, 0.12, "square") * env(0.12, 0.002, 0.08), 0.002, 0.02) * 0.25, bell(0.4, f, 0.25) * 0.3), i * 0.07) for i, f in enumerate(notes)])
    siren = osc(curve(1.2, (0, 700), (0.5, 1300), (1, 700)), 1.2, "tri") * env(1.2, 0.05, 0.5, 0.4) * 0.18
    return reverb(mix((run, 0), (siren, 0.35)), 1.0, 0.4, 0.2)


@sound("jackpot", "gamble", "JACKPOT!")
def _(v):
    chord = [523.25, 659.25, 783.99]
    fan = mix(*[(bell(1.6, f * m, 0.8) * 0.35, i * 0.1) for i, (f, m) in enumerate([(c, k) for k in (1, 2) for c in chord])])
    stab = mix(*[(fade(osc(f, 0.9, "saw") * env(0.9, 0.01, 0.4), 0.002, 0.1) * 0.12, 0.65) for f in [523.25, 659.25, 783.99, 1046.5]])
    stab = lp(stab, 3500)
    coins = grains(2.6, 30, lambda: metal(0.25, rnd(2800, 5200), 0.1, 1.3) * rnd(0.1, 0.3))
    boom_ = boom(1.5, 400, 0.5, 45, 0.7, 1.5) * 0.6
    return reverb(mix((boom_, 0.6), (fan, 0), (stab, 0), (coins, 0.6)), 1.8, 0.6, 0.3)


@sound("gamble_miss", "gamble", "The reels come up empty")
def _(v):
    down = mix(*[(fade(osc(f, 0.3, "tri") * env(0.3, 0.005, 0.15), 0.002, 0.04) * 0.4, i * 0.16) for i, f in enumerate([392.0, 349.2, 293.7, 246.9])])
    thud = thump(0.5, 90, 40, 0.06, 0.2, 0.2) * 0.5
    return mix((down, 0), (thud, 0.6))


@sound("jackpot_pulse", "gamble", "Cursed energy overflows")
def _(v):
    swell = reverse(whoosh(0.5, 300, 2500, 1.2, 0.6, "pink", 0.3)) * 0.4
    glow = partials(0.8, [392, 588, 784], [0.4, 0.3, 0.25], [0.3, 0.2, 0.15])
    return mix((swell, 0), (glow, 0.4))


# ============================================================== Rika, the Queen of Curses
# Her voice is two at once: a girl's, high and breathy, and something enormous underneath it.

def rika_voice(d, hi0, hi1, lo0, lo1, vowels, rough=0.6):
    girl = voice(d, hi0, hi1, vowels, 0.3, 8, 6, 0.05) * 0.55
    beast = voice(d, lo0, lo1, ["o", "u", "o"], rough + 0.6, 5, 9, 0.07)
    return girl + drive(beast, 2.5) * 0.7


@sound("rika_voice", "curse", "Rika murmurs", 3)
def _(v):
    d = rnd(1.6, 2.2)
    x = rika_voice(d, [480, 560, 420][v], [380, 470, 520][v], 75, 58, [["i", "a"], ["a", "i", "a"], ["u", "i"]][v])
    breath = formant(noise(d, "pink"), ["i", "a"], q=9) * 0.8
    a = curve(d, (0, 0), (0.3, 1), (d - 0.5, 0.8), (d, 0))
    return reverb((x * 0.6 + gate(breath, 5, 0.6, 0.03) * 0.5) * a, 2.0, 0.8, 0.45, 3500)


@sound("rika_scream", "curse", "Rika screams")
def _(v):
    d = 2.4
    x = rika_voice(d, 900, 1250, 95, 60, ["a", "i", "a", "e"], 1.0)
    burst = bp(noise(d, "white"), 1200, 6000) * curve(d, (0, 0), (0.05, 1), (0.6, 0.3), (d, 0)) * 0.6
    sub = boom(d, 220, 0.6, 40, 0.9, 2.0) * 0.5
    return reverb(drive(x * curve(d, (0, 0), (0.06, 1), (d - 0.5, 0.7), (d, 0)), 2.5) * 0.7 + burst + sub, 2.6, 0.9, 0.45, 4000)


@sound("rika_sweep", "curse", "A giant arm sweeps")
def _(v):
    sw = whoosh(0.7, 200, 1800, 1.2, 0.45, "pink", 0.35) * 1.3
    cloth = gate(bp(noise(0.7), 800, 4000), 26, 0.5) * curve(0.7, (0, 0), (0.3, 0.6), (0.7, 0)) * 0.4
    return mix((sw, 0), (cloth, 0.05))


@sound("rika_grab", "curse", "Rika seizes someone")
def _(v):
    snatch = whoosh(0.25, 500, 3000, 2, 0.3, "white", 0.15) * 0.8
    smack = thump(0.5, 160, 50, 0.04, 0.15, 0.7) * 1.2
    growl = rika_voice(0.9, 300, 260, 70, 60, ["a", "u"]) * curve(0.9, (0, 0), (0.1, 1), (0.9, 0)) * 0.5
    return reverb(mix((snatch, 0), (smack, 0.2), (growl, 0.25)), 1.2, 0.5, 0.25)


@sound("rika_crush", "curse", "Something is crushed", 3)
def _(v):
    creak = sweep(noise(0.4, "brown"), curve(0.4, (0, 300), (0.4, 1200)), 6) * env(0.4, 0.01, 0.3) * 1.6
    cracks = grains(0.35, 40, lambda: hp(noise(0.015), 2500) * env(0.015, 0.0005, 0.005) * rnd(0.3, 0.9))
    return mix((creak, 0), (cracks, 0.08))


@sound("rika_lunge", "curse", "Rika lunges")
def _(v):
    sw = whoosh(0.6, 150, 1400, 1, 0.5, "pink", 0.3) * 1.2
    growl = rika_voice(0.8, 700, 900, 85, 70, ["a", "i"]) * curve(0.8, (0, 0), (0.1, 1), (0.8, 0)) * 0.5
    return mix((sw, 0), (growl, 0))


@sound("rika_copy", "curse", "Rika copies a technique")
def _(v):
    d = 1.8
    inhale = reverse(whoosh(0.8, 400, 5000, 1.3, 0.7, "pink", 0.3)) * 0.6
    mirror = mix(*[(bell(1.2, f, 0.7) * 0.25, 0.75 + i * 0.07) for i, f in enumerate([1318.5, 1760.0, 1318.5 * 1.5])])
    whisper = formant(noise(1.0, "pink"), ["i", "a", "i"], q=10) * curve(1.0, (0, 0), (0.3, 1), (1, 0)) * 1.2
    return reverb(mix((inhale, 0), (mirror, 0), (gate(whisper, 7, 0.6, 0.02), 0.8)), 2.0, 0.8, 0.4, 6000)


@sound("rika_manifest", "curse", "Rika manifests fully")
def _(v):
    d = 4.0
    roar = rika_voice(d, 620, 980, 55, 42, ["a", "o", "a", "i"], 1.4) * curve(d, (0, 0), (0.5, 1), (d - 0.8, 0.85), (d, 0))
    swell = reverse(whoosh(1.2, 200, 3000, 1, 0.8, "pink", 0.4)) * 0.6
    sub = boom(3.0, 260, 0.8, 32, 1.3, 2.2) * 0.7
    choir = sum(osc(f * (1 + 0.004 * osc(5 + i, d)), d, "saw") for i, f in enumerate([440, 554.4, 659.3, 880])) * 0.04
    choir = formant(choir, ["a", "o"], q=6) * curve(d, (0, 0), (1.2, 1), (d, 0))
    return reverb(mix((swell, 0), (drive(roar, 2.5) * 0.7, 0.9), (sub, 1.0), (choir, 1.0)), 3.0, 0.95, 0.5, 3500)


# ============================================================== polish: swings, impacts, terrain, corruption

@sound("swing_light", "polish", "Blade swings", 3)
def _(v):
    sw = whoosh(0.2, rnd(1800, 2600), rnd(7500, 10000), 2.6, 0.32, "white", 0.15)
    air = whoosh(0.26, rnd(500, 800), rnd(2500, 3500), 1.2, 0.4, "pink", 0.2) * 0.4
    return mix((sw, 0), (air, 0.01))


@sound("swing_heavy", "polish", "Heavy weapon swings", 3)
def _(v):
    w = whoosh(0.42, rnd(160, 240), rnd(1100, 1600), 1.1, 0.5, "pink", 0.26)
    low = lp(noise(0.42, "brown"), 300) * env(0.42, 0.12, 0.2) * 0.6
    return mix((w, 0), (low, 0.02))


@sound("impact_heavy", "polish", "Heavy impact", 2)
def _(v):
    hit = boom(1.6, 700, 0.5, rnd(42, 52), 1.1, 2.4)
    crack = bp(noise(0.08), 1500, 7000) * env(0.08, 0.0005, 0.02) * 0.7
    debris = grains(0.9, 26, lambda: lp(noise(0.04), rnd(900, 2600)) * env(0.04, 0.001, 0.015) * rnd(0.15, 0.45))
    return reverb(mix((crack, 0), (hit, 0.005), (debris, 0.12)), 1.6, 0.6, 0.28, 3500)


@sound("impact_massive", "polish", "The ground erupts")
def _(v):
    hit = boom(3.2, 420, 1.1, 34, 1.4, 3.0)
    crack = bp(noise(0.15), 900, 6000) * env(0.15, 0.001, 0.05) * 0.8
    rumble = lp(noise(3.0, "brown"), 160) * curve(3.0, (0, 0), (0.1, 1), (3.0, 0)) * 0.7
    debris = grains(2.4, 30, lambda: lp(noise(0.05), rnd(700, 2400)) * env(0.05, 0.001, 0.02) * rnd(0.15, 0.5))
    return reverb(mix((crack, 0), (hit, 0.01), (rumble, 0.05), (debris, 0.3)), 2.4, 0.8, 0.32, 3000)


@sound("terrain_heal", "polish", "Broken ground rebuilds")
def _(v):
    stones = grains(0.9, 34, lambda: lp(noise(0.03), rnd(1200, 3200)) * env(0.03, 0.001, 0.01) * rnd(0.2, 0.6))
    shimmer = sum(osc(rnd(600, 1400) * curve(0.9, (0, 0.8), (0.9, 1.0)), 0.9) * rnd(0.05, 0.12) for _ in range(5)) * curve(0.9, (0, 0), (0.6, 1), (0.9, 0))
    return reverb(mix((reverse(stones), 0), (shimmer, 0.0)), 1.0, 0.5, 0.3, 5000)


@sound("corruption_whisper", "polish", "The armour whispers", 3)
def _(v):
    d = rnd(1.4, 2.0)
    breath = formant(noise(d, "pink"), ["ah", "i", "u"])
    breath *= curve(d, (0, 0), (0.3, 1), (d * 0.7, 0.8), (d, 0)) * 0.8
    low = osc(curve(d, (0, rnd(70, 90)), (d, rnd(55, 70))), d, "saw") * 0.15 * curve(d, (0, 0), (0.5, 1), (d, 0))
    return reverb(echo(mix((breath, 0), (lp(low, 400), 0)), 0.18, 0.35, 3), 2.0, 0.8, 0.45, 3000)


@sound("reel_rattle", "polish", "Chain reels in")
def _(v):
    links = grains(0.7, 40, lambda: metal(0.06, rnd(1800, 3200), 0.04, 0.8) * rnd(0.2, 0.5))
    drag = bp(noise(0.7), 600, 2500) * curve(0.7, (0, 0.6), (0.7, 0)) * 0.3
    return mix((links, 0), (drag, 0))


# ============================================================== batch four: canon cursed objects

@sound("confiscate", "batch4", "Confiscation")
def _(v):
    knock = mix(*[(thump(0.35, 260, 90, 0.03, 0.12, 0.8) * 0.9, i * 0.16) for i in range(2)])
    chime = bell(2.2, 392, 0.8) * 0.35 + bell(2.2, 587.3, 0.7) * 0.25
    chains = grains(0.6, 30, lambda: metal(0.05, rnd(1500, 2800), 0.03, 0.8) * rnd(0.1, 0.3))
    low = lp(noise(1.6, "brown"), 120) * curve(1.6, (0, 0), (0.3, 1), (1.6, 0)) * 0.6
    return reverb(mix((knock, 0), (chime, 0.34), (chains, 0.36), (low, 0.3)), 2.4, 0.8, 0.35, 4500)


@sound("rika_arm", "batch4", "Rika reaches out")
def _(v):
    d = 1.6
    tear = sweep(noise(d, "pink"), (200, 3500), 3) * curve(d, (0, 0), (0.15, 1), (0.6, 0.5), (d, 0))
    scream = formant(osc(curve(d, (0, 420), (0.5, 620), (d, 380)), d, "saw") * 0.6 + 0.4 * noise(d, "pink"), ["ah", "i", "ah"])
    scream *= curve(d, (0, 0), (0.25, 1), (1.1, 0.7), (d, 0)) * 0.55
    sub = thump(1.2, 80, 30, 0.2, 0.6, 0.1)
    return reverb(mix((tear, 0), (drive(scream, 2.2), 0.12), (sub, 0.45)), 2.2, 0.8, 0.35, 5000)


@sound("blood_arrow", "batch4", "Blood arrows loosed")
def _(v):
    twang = partials(0.5, [rnd(110, 130), rnd(220, 260), rnd(330, 390)], [0.18, 0.12, 0.08]) * 0.5
    wet = sweep(noise(0.3, "pink"), (600, 2400), 3) * env(0.3, 0.005, 0.1) * 0.5
    zip_ = whoosh(0.35, 900, 6000, 2.2, 0.3, "white", 0.15) * 0.5
    return mix((twang, 0), (wet, 0), (zip_, 0.03))


@sound("blood_arrow_hit", "batch4", "Blood arrow strikes", 2)
def _(v):
    thud = thump(0.25, rnd(180, 220), 70, 0.02, 0.08, 0.6)
    splat = lp(noise(0.2, "pink"), 2500) * env(0.2, 0.002, 0.06) * 0.6
    return mix((thud, 0), (splat, 0))


@sound("revolver_shot", "batch4", "Revolver fires", 3)
def _(v):
    crack = bp(noise(0.12), 900, 9000) * env(0.12, 0.0003, 0.02) * 1.2
    body = boom(0.9, 1500, 0.18, rnd(60, 75), 0.6, 3.0) * 0.8
    tail = reverb(lp(noise(0.6, "pink"), 1800) * env(0.6, 0.005, 0.2) * 0.3, 1.0, 0.5, 0.4, 3000)
    return mix((crack, 0), (body, 0), (tail, 0.02))


@sound("revolver_construct", "batch4", "Construction round fires")
def _(v):
    whine = sum(osc(curve(0.5, (0, f), (0.5, f * 1.6)), 0.5) * 0.12 for f in (880, 1320, 1760)) * curve(0.5, (0, 0), (0.45, 1), (0.5, 0))
    crack = bp(noise(0.15), 700, 9000) * env(0.15, 0.0003, 0.03) * 1.3
    body = boom(1.8, 900, 0.5, 48, 1.0, 3.0)
    ring = bell(1.6, 1046.5, 0.6) * 0.18
    return reverb(mix((whine, 0), (crack, 0.5), (body, 0.5), (ring, 0.52)), 1.8, 0.7, 0.35, 4000)


@sound("revolver_reload", "batch4", "Revolver reloads")
def _(v):
    clicks = mix(*[(metal(0.04, rnd(2500, 3600), 0.02, 1.0) * 0.6, t) for t in (0.0, 0.18, 0.26, 0.34, 0.42, 0.50, 0.58, 0.66)])
    spin = grains(0.5, 50, lambda: metal(0.02, rnd(3000, 4500), 0.01, 0.8) * rnd(0.05, 0.15))
    snap = metal(0.08, 1800, 0.05, 1.2) * 0.8
    return mix((clicks, 0), (spin, 0.75), (snap, 1.2))


@sound("vibraslap", "batch4", "Vibraslap rattles", 3)
def _(v):
    d = rnd(0.9, 1.2)
    hit = thump(0.15, 600, 300, 0.01, 0.05, 1.0) * 0.6
    rate = rnd(26, 32)
    rattle = gate(bp(noise(d), 1500, 6000) + 0.5 * metal(d, rnd(2200, 2800), 0.3, 1.2), rate, 0.25) * curve(d, (0, 1), (d, 0), kind="lin") ** 2
    box = lp(gate(noise(d, "pink"), rate, 0.3), 900) * curve(d, (0, 0.6), (d, 0)) * 0.5
    return reverb(mix((hit, 0), (rattle, 0.005), (box, 0.005)), 0.8, 0.4, 0.2, 6000)


@sound("rot", "batch4", "Rot spreads")
def _(v):
    d = 1.4
    sizzle = crackle(d, 90, 1200, 7000, 0.004) * curve(d, (0, 0), (0.2, 1), (d, 0)) * 0.5
    wet = sweep(noise(d, "pink"), (300, 900), 4) * curve(d, (0, 0), (0.3, 0.7), (d, 0)) * 0.6
    groan = lp(osc(curve(d, (0, 70), (d, 50)), d, "saw"), 300) * curve(d, (0, 0), (0.5, 1), (d, 0)) * 0.3
    return reverb(mix((sizzle, 0), (wet, 0), (groan, 0.1)), 1.4, 0.6, 0.35, 3000)


# ============================================================== dodge (every sorcerer)

@sound("dodge", "batch4", "Dodge", 3)
def _(v):
    scuff = lp(noise(0.12, "pink"), rnd(1800, 2600)) * env(0.12, 0.002, 0.05) * 0.5
    rush = whoosh(0.28, rnd(500, 800), rnd(3500, 5000), 2.0, 0.2, "pink", 0.12) * 0.7
    cloth = bp(noise(0.18), 1200, 4000) * env(0.18, 0.01, 0.06) * 0.25
    return mix((scuff, 0), (rush, 0.01), (cloth, 0.03))


@sound("dodge_perfect", "batch4", "Perfect dodge")
def _(v):
    shimmer = sum(bell(1.0, f, 0.5) * a for f, a in ((1318.5, 0.2), (1975.5, 0.14), (2637, 0.08)))
    rev = sweep(noise(0.4, "white"), (6000, 1200), 2) * curve(0.4, (0, 0), (0.05, 1), (0.4, 0)) * 0.3
    tick = metal(0.05, 3200, 0.02, 1.0) * 0.4
    return reverb(mix((tick, 0), (rev, 0), (shimmer, 0.02)), 1.2, 0.6, 0.3, 7000)


# ============================================================== the curses' domains

@sound("domain_swarm", "batch4", "Shikigami swarm", 2)
def _(v):
    d = 0.9
    rush = sweep(noise(d, "pink"), (400, 3000), 3) * curve(d, (0, 0), (0.25, 1), (d, 0)) * 0.6
    flaps = grains(d, 70, lambda: bp(noise(0.03), rnd(800, 2400), rnd(3000, 6000)) * rnd(0.2, 0.5))
    splash = lp(noise(0.5, "white"), 4000) * env(0.5, 0.01, 0.2) * 0.4
    return reverb(mix((rush, 0), (flaps, 0.05), (splash, 0.35)), 1.2, 0.6, 0.3, 5000)


@sound("domain_roots", "batch4", "Roots bind", 2)
def _(v):
    d = 0.8
    creak = lp(osc(curve(d, (0, rnd(70, 90)), (d, rnd(50, 60))), d, "saw"), 600) * curve(d, (0, 0), (0.1, 1), (d, 0)) * 0.5
    snaps = mix(*[(thump(0.08, rnd(300, 500), 120, 0.002, 0.03, 0.9) * 0.5, t) for t in (0.0, 0.07, 0.15, 0.31)])
    earth = lp(noise(d, "brown"), 300) * curve(d, (0, 0), (0.1, 1), (d, 0)) * 0.7
    return reverb(mix((earth, 0), (snaps, 0), (creak, 0.1)), 1.0, 0.5, 0.3, 3000)


@sound("domain_maw", "batch4", "A mouth snaps shut", 2)
def _(v):
    gape = lp(noise(0.4, "pink"), 900) * curve(0.4, (0, 0), (0.3, 0.6), (0.4, 0)) * 0.5
    bite = mix((thump(0.3, rnd(160, 200), 50, 0.002, 0.1, 1.0), 0), (metal(0.06, rnd(1800, 2400), 0.03, 1.0) * 0.4, 0))
    wet = bp(noise(0.3, "pink"), 500, 2500) * env(0.3, 0.005, 0.1) * 0.5
    return reverb(mix((gape, 0), (bite, 0.38), (wet, 0.39)), 1.0, 0.5, 0.3, 4000)


@sound("domain_embrace", "batch4", "Rika holds tight")
def _(v):
    d = 1.4
    hum = formant(osc(curve(d, (0, 330), (d, 300)), d, "saw") * 0.5 + 0.5 * noise(d, "pink"), ["u", "ah", "u"]) * curve(d, (0, 0), (0.4, 1), (d, 0)) * 0.35
    squeeze = lp(noise(0.6, "brown"), 400) * curve(0.6, (0, 0), (0.3, 1), (0.6, 0)) * 0.8
    chime = bell(1.2, 784, 0.5) * 0.12
    return reverb(mix((hum, 0), (squeeze, 0.1), (chime, 0.2)), 2.0, 0.7, 0.35, 5000)


# ============================================================== Sukuna

@sound("shrine_cleave", "batch4", "Cleave", 2)
def _(v):
    cut = bp(noise(0.12), 2500, 11000) * env(0.12, 0.0005, 0.03) * 1.2
    cut2 = bp(noise(0.1), 2000, 9000) * env(0.1, 0.0005, 0.03) * 0.9
    meat = lp(noise(0.25, "pink"), 1400) * env(0.25, 0.003, 0.08) * 0.6
    ring = metal(0.5, rnd(3200, 4200), 0.25, 0.9) * 0.15
    return mix((cut, 0), (cut2, 0.045), (meat, 0.01), (ring, 0))


@sound("fuga_charge", "batch4", "Flame bow drawn")
def _(v):
    d = 1.6
    roar = lp(noise(d, "brown"), 500) * curve(d, (0, 0), (1.4, 1), (d, 0.8)) * 0.8
    crackle_ = crackle(d, 60, 1500, 8000, 0.004) * curve(d, (0, 0), (d, 1)) * 0.5
    creak = osc(curve(d, (0, 90), (d, 140)), d, "saw") * curve(d, (0, 0), (0.6, 0.3), (d, 0.5)) * 0.25
    return reverb(mix((roar, 0), (crackle_, 0), (lp(creak, 900), 0)), 1.2, 0.5, 0.3, 4000)


@sound("fuga_release", "batch4", "Flame arrow loosed")
def _(v):
    twang = partials(0.6, [70, 140, 210], [0.4, 0.25, 0.15]) * env(0.6, 0.002, 0.25)
    roar = sweep(noise(1.0, "pink"), (3000, 400), 2) * curve(1.0, (0, 1), (1.0, 0)) * 0.9
    return reverb(mix((twang, 0), (roar, 0.01)), 1.5, 0.6, 0.3, 4000)


@sound("fuga_burst", "batch4", "Flame arrow explodes")
def _(v):
    body = boom(2.4, 600, 0.6, 38, 1.4, 3.0)
    fire = lp(noise(2.0, "pink"), 3000) * curve(2.0, (0, 0), (0.05, 1), (2.0, 0)) * 0.6
    cr = crackle(2.0, 70, 1200, 7000, 0.004) * curve(2.0, (0, 1), (2.0, 0)) * 0.4
    return reverb(mix((body, 0), (fire, 0.02), (cr, 0.1)), 2.5, 0.8, 0.35, 3500)


@sound("shrine_open", "batch4", "Malevolent Shrine")
def _(v):
    d = 4.0
    gong = partials(d, [55, 82.5, 110, 146.8, 220], [0.5, 0.3, 0.25, 0.15, 0.08]) * env(d, 0.01, 1.6)
    chant = formant(osc(curve(d, (0, 98), (d, 92)), d, "saw") * 0.6 + 0.4 * noise(d, "pink"), ["o", "ah", "u", "ah"]) * curve(d, (0, 0), (0.8, 0.5), (3, 0.5), (d, 0)) * 0.35
    rumble = lp(noise(d, "brown"), 120) * curve(d, (0, 0), (0.5, 1), (d, 0)) * 0.7
    return reverb(mix((gong, 0), (chant, 0.3), (rumble, 0)), 4.0, 0.85, 0.4, 3000)


@sound("shrine_rain", "batch4", "Cuts rain down", 3)
def _(v):
    d = 0.6
    cuts = mix(*[(bp(noise(0.06), rnd(2000, 4000), rnd(8000, 12000)) * env(0.06, 0.0005, 0.015) * rnd(0.4, 0.9), rnd(0, d - 0.06)) for _ in range(7)])
    return reverb(cuts, 0.8, 0.4, 0.25, 9000)


@sound("sukuna_laugh", "batch4", "Sukuna laughs")
def _(v):
    d = 1.8
    out = np.zeros(int(d * SR))
    for i, t in enumerate([0.0, 0.28, 0.52, 0.74, 0.95, 1.18]):
        dur = 0.22
        h = formant(osc(curve(dur, (0, 120 - i * 4), (dur, 100 - i * 4)), dur, "saw") * 0.7 + 0.3 * noise(dur, "pink"), ["ah", "a"]) * env(dur, 0.01, 0.08)
        s0 = int(t * SR)
        out[s0:s0 + len(h)] += h[:len(out) - s0] * (1 - i * 0.1)
    return reverb(drive(out * 0.8, 1.6), 1.6, 0.6, 0.3, 4000)


@sound("sukuna_emerge", "batch4", "Sukuna tears free")
def _(v):
    d = 3.0
    tear = sweep(noise(d, "pink"), (150, 4000), 3) * curve(d, (0, 0), (2.4, 1), (2.6, 1), (d, 0)) * 0.6
    heart = mix(*[(thump(0.3, 60, 30, 0.01, 0.12, 0.9) * (0.5 + 0.2 * i), 0.4 * i) for i in range(6)])
    hit = boom(2.0, 800, 0.4, 42, 1.2, 3.0)
    return reverb(mix((heart, 0), (tear, 0), (hit, 2.5)), 3.0, 0.85, 0.35, 3500)


@sound("altar_offer", "batch4", "A finger is offered")
def _(v):
    thud = thump(0.3, 140, 60, 0.005, 0.1, 0.7) * 0.6
    bell_ = bell(1.6, 311, 0.7) * 0.25 + bell(1.6, 466, 0.6) * 0.12
    return reverb(mix((thud, 0), (bell_, 0.05)), 1.8, 0.7, 0.3, 4000)


@sound("altar_ritual", "batch4", "The ritual begins")
def _(v):
    d = 5.0
    drone = lp(osc(curve(d, (0, 55), (d, 62)), d, "saw"), 300) * curve(d, (0, 0), (2, 0.8), (d, 1)) * 0.5
    chant = formant(osc(curve(d, (0, 110), (d, 104)), d, "saw") * 0.5 + 0.5 * noise(d, "pink"), ["u", "o", "ah", "o", "u"]) * curve(d, (0, 0), (1.5, 0.4), (d, 0.6)) * 0.35
    rumble = lp(noise(d, "brown"), 100) * curve(d, (0, 0), (d, 1)) * 0.8
    return reverb(mix((drone, 0), (chant, 0.5), (rumble, 0)), 3.5, 0.85, 0.4, 3000)


# ============================================================== Infinity (Limitless, Six Eyes)

@sound("infinity_on", "gojo", "Infinity rises")
def _(v):
    d = 1.4
    hum = osc(curve(d, (0, 180), (d, 240)), d) * 0.4 + osc(curve(d, (0, 361), (d, 482)), d) * 0.2
    hum *= curve(d, (0, 0), (0.25, 1), (d, 0))
    glass = mix(*[(bell(1.1, f, 0.6) * 0.25, i * 0.05) for i, f in enumerate([1568, 2093, 2637])])
    air = whoosh(1.0, 2000, 300, 1.4, 0.3, "pink", 0.2)
    return reverb(mix((hum, 0, 1.0), (glass, 0.05, 0.6), (air, 0, 0.3)), 1.6, 0.6, 0.35, 7000)


@sound("infinity_off", "gojo", "Infinity drops")
def _(v):
    d = 0.9
    hum = osc(curve(d, (0, 240), (d, 120)), d) * curve(d, (0, 0.5), (d, 0)) * 0.6
    air = whoosh(0.7, 400, 2500, 1.4, 0.4, "pink", 0.2)
    return reverb(mix((hum, 0, 1.0), (air, 0, 0.35)), 1.2, 0.5, 0.3, 6000)


@sound("infinity_block", "gojo", "Stopped by Infinity", 3)
def _(v):
    # a hit that never arrives: a soft glassy stop, slowing to nothing
    d = 0.55
    f0 = rnd(900, 1300)
    tone = osc(curve(d, (0, f0), (d, f0 * 0.6)), d) * env(d, 0.002, 0.35) * 0.5
    ring = partials(0.5, [f0 * 2.01, f0 * 3.2], [0.3, 0.2], [0.25, 0.12])
    thud = lp(noise(0.12, "pink"), 500) * env(0.12, 0.002, 0.06) * 0.6
    return reverb(mix((tone, 0, 1.0), (ring, 0, 0.7), (thud, 0, 0.5)), 0.9, 0.4, 0.3, 6000)


@sound("infinity_break", "gojo", "Infinity shatters")
def _(v):
    shards = grains(0.8, 70, lambda: partials(0.25, [rnd(2500, 7000)], [0.1]) * rnd(0.2, 0.6))
    crack = drive(hp(noise(0.25), 1200) * env(0.25, 0.001, 0.08), 3) * 0.7
    drop = osc(curve(1.0, (0, 300), (1.0, 60)), 1.0) * curve(1.0, (0, 0.7), (1.0, 0))
    return reverb(mix((crack, 0, 1.0), (shards, 0.02, 0.6), (drop, 0, 0.6)), 1.5, 0.6, 0.35, 6000)
