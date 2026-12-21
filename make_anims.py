"""Builds the technique player animations (GeckoLib/Bedrock JSON) from readable keyframe tables.
Rotations are degrees. Arms: x < 0 raises the arm forward; for right_arm y < 0 swings the hand inward, for left_arm y > 0."""
import json, math, os, sys

N = [0, 0, 0]
OUT = {"right_arm": [-15, 0, 80], "left_arm": [-15, 0, -80], "torso": [5, 0, 0], "head": [-5, 0, 0], "right_leg": [0, 0, 5], "left_leg": [0, 0, -5]}
TOGETHER = {"right_arm": [-80, -40, 0], "left_arm": [-80, 40, 0], "torso": N, "head": [8, 0, 0], "right_leg": [0, 0, 8], "left_leg": [0, 0, -8]}
WOUND = {"right_arm": [-60, -25, 0], "left_arm": [-85, 45, 0], "torso": [0, 35, 0], "head": [0, -30, 0], "right_leg": [15, 0, 5], "left_leg": [-15, 0, -5]}
NEUTRAL = {"right_arm": N, "left_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N}

# Animations that hold their last frame until the next one is triggered.
HOLD = {"purple_arms_out", "purple_charge", "leap_launch", "axe_windup", "kamutoke_raise", "ratio_ready", "stunned", "gate_open", "broom_ride", "nue_hang", "blood_compress", "uzumaki", "proj_dash"}

ANIMS = {
    # Hollow Purple, split into the QTE stages: arms out (Blue, then Red) -> hands together and wind up (charging) -> release
    "purple_arms_out": {0.00: NEUTRAL, 0.25: OUT},
    "purple_charge": {0.00: OUT, 0.30: TOGETHER, 0.55: WOUND},
    "purple_release": {
        0.00: WOUND,
        0.12: {"right_arm": [-95, 10, 0], "left_arm": [-10, 0, -35], "torso": [8, -30, 0], "head": [0, 28, 0], "right_leg": [22, 0, 0], "left_leg": [-25, 0, 0]},
        0.50: {"right_arm": [-92, 10, 0], "left_arm": [-8, 0, -30], "torso": [6, -26, 0], "head": [0, 24, 0], "right_leg": [20, 0, 0], "left_leg": [-22, 0, 0]},
        0.90: NEUTRAL,
    },
    # Hollow Purple: arms out (red right, blue left) -> hands meet -> twist -> right-arm thrust
    "hollow_purple": {
        0.00: {"right_arm": N, "left_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N},
        0.25: {"right_arm": [-15, 0, 80], "left_arm": [-15, 0, -80], "torso": [5, 0, 0], "head": [-5, 0, 0], "right_leg": [0, 0, 5], "left_leg": [0, 0, -5]},
        0.55: {"right_arm": [-70, -20, 25], "left_arm": [-70, 20, -25], "torso": N, "head": N, "right_leg": [0, 0, 8], "left_leg": [0, 0, -8]},
        0.85: {"right_arm": [-80, -40, 0], "left_arm": [-80, 40, 0], "torso": N, "head": [8, 0, 0], "right_leg": [0, 0, 8], "left_leg": [0, 0, -8]},
        1.00: {"right_arm": [-60, -25, 0], "left_arm": [-85, 45, 0], "torso": [0, 35, 0], "head": [0, -30, 0], "right_leg": [15, 0, 5], "left_leg": [-15, 0, -5]},
        1.12: {"right_arm": [-95, 10, 0], "left_arm": [-10, 0, -35], "torso": [8, -30, 0], "head": [0, 28, 0], "right_leg": [22, 0, 0], "left_leg": [-25, 0, 0]},
        1.50: {"right_arm": [-92, 10, 0], "left_arm": [-8, 0, -30], "torso": [6, -26, 0], "head": [0, 24, 0], "right_leg": [20, 0, 0], "left_leg": [-22, 0, 0]},
        1.90: {"right_arm": N, "left_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N},
    },
    # Red: Red fires instantly, so the point lands fast: snap the right arm out, kick from the recoil, hold, relax
    "red": {
        0.00: {"right_arm": N, "left_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N},
        0.06: {"right_arm": [-70, -25, 0], "left_arm": [10, 0, -10], "torso": [0, 20, 0], "head": [0, -18, 0]},
        0.14: {"right_arm": [-92, -2, 0], "left_arm": [20, 0, -15], "torso": [3, -12, 0], "head": [0, 10, 0], "right_leg": [12, 0, 0], "left_leg": [-14, 0, 0]},
        0.26: {"right_arm": [-118, 0, 6], "left_arm": [22, 0, -18], "torso": [-6, -8, 0], "head": [-8, 8, 0], "right_leg": [16, 0, 0], "left_leg": [-16, 0, 0]},
        0.55: {"right_arm": [-96, -2, 0], "left_arm": [15, 0, -12], "torso": [0, -10, 0], "head": [0, 10, 0], "right_leg": [12, 0, 0], "left_leg": [-12, 0, 0]},
        0.95: {"right_arm": N, "left_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N},
    },
    # Blue: left palm thrust toward the target, a strained hold while it pulls, then a yank back toward the body
    "blue": {
        0.00: {"left_arm": N, "right_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N},
        0.12: {"left_arm": [-80, 30, -10], "right_arm": [10, 0, 12], "torso": [0, -20, 0], "head": [0, 15, 0]},
        0.25: {"left_arm": [-95, 8, 0], "right_arm": [15, 0, 15], "torso": [2, -15, 0], "head": [0, 12, 0], "left_leg": [-12, 0, 0], "right_leg": [12, 0, 0]},
        0.55: {"left_arm": [-97, 10, 3], "right_arm": [15, 0, 15], "torso": [2, -15, 0], "head": [0, 12, 0], "left_leg": [-12, 0, 0], "right_leg": [12, 0, 0]},
        0.75: {"left_arm": [-93, 6, -3], "right_arm": [15, 0, 15], "torso": [2, -15, 0], "head": [0, 12, 0], "left_leg": [-12, 0, 0], "right_leg": [12, 0, 0]},
        1.00: {"left_arm": [-70, 25, 0], "right_arm": [10, 0, 12], "torso": [-8, -5, 0], "head": [-6, 5, 0], "left_leg": [-6, 0, 0], "right_leg": [10, 0, 0]},
        1.45: {"left_arm": N, "right_arm": N, "torso": N, "head": N, "right_leg": N, "left_leg": N},
    },
}

# ---- Heavenly Restriction physical arts. "body" moves/tilts the whole player; "body.pos" etc. are position channels (pixels).
DASH = {"body.pos": [0, -2, 0], "right_arm": [55, 0, 14], "left_arm": [55, 0, -14], "right_leg": [-45, 0, 0], "left_leg": [38, 0, 0], "head": [-24, 0, 0], "torso": N}
CHARGED = {"body.pos": [0, -1.5, 0], "torso": [0, 38, 0], "right_arm": [35, 0, 18], "left_arm": [-70, -20, 0], "head": [0, -34, 0], "right_leg": [16, 0, 8], "left_leg": [-20, 0, -6]}
PUNCH = {"body.pos": [0, -2, 0], "torso": [0, -36, 0], "right_arm": [-96, -8, 0], "left_arm": [38, 0, -16], "head": [0, 30, 0], "right_leg": [26, 0, 0], "left_leg": [-32, 0, 0]}
NB = dict(NEUTRAL, **{"body.pos": N})
AIR = {"body.pos": N, "right_leg": [-70, 0, 10], "left_leg": [-62, 0, -10], "right_arm": [-170, 0, 16], "left_arm": [-170, 0, -16], "head": [-16, 0, 0], "torso": N}
SLAM = {"body.pos": [0, -5, 0], "right_arm": [-52, 0, 10], "left_arm": [-52, 0, -10], "right_leg": [-58, 0, 22], "left_leg": [12, 0, -26], "head": [-28, 0, 0], "torso": N}
ANIMS.update({
    "flash_step": {0.00: NB, 0.04: DASH, 0.30: DASH, 0.50: NB},
    "crush_charge": {0.00: NB, 0.12: CHARGED, 0.45: CHARGED, 0.65: NB},
    "crushing_blow": {0.00: CHARGED, 0.07: PUNCH, 0.35: dict(PUNCH, **{"right_arm": [-92, -6, 0]}), 0.62: NB},
    "leap_launch": {0.00: NB, 0.10: {"body.pos": [0, -4, 0], "right_leg": [-38, 0, 0], "left_leg": [-38, 0, 0],
                                     "right_arm": [42, 0, 16], "left_arm": [42, 0, -16], "head": [-10, 0, 0], "torso": N}, 0.26: AIR, 0.45: AIR},
    "leap_slam": {0.00: AIR, 0.06: SLAM, 0.45: SLAM, 0.80: NB},
    "unshackled": {0.00: NB,
                   0.25: {"body.pos": [0, -2, 0], "right_arm": [-76, 36, 0], "left_arm": [-76, -36, 0], "head": [16, 0, 0], "right_leg": [0, 0, 8], "left_leg": [0, 0, -8], "torso": N},
                   0.52: {"body.pos": N, "right_arm": [22, 0, 72], "left_arm": [22, 0, -72], "head": [-32, 0, 0], "right_leg": [0, 0, 14], "left_leg": [0, 0, -14], "torso": N},
                   1.00: {"body.pos": N, "right_arm": [18, 0, 66], "left_arm": [18, 0, -66], "head": [-26, 0, 0], "right_leg": [0, 0, 14], "left_leg": [0, 0, -14], "torso": N},
                   1.30: NB},
})

# ---- Cursed tools
ANIMS.update({
    # Playful Cloud whirlwind: crouch, arm swung out wide holding the staff (the whole-body spin is applied by PlayerLean)
    "cloud_spin": {0.00: NB,
                   0.06: {"body.pos": [0, -2, 0], "right_arm": [-80, 0, 70], "left_arm": [-20, 0, -40], "head": [0, 0, 0], "right_leg": [-20, 0, 14], "left_leg": [20, 0, -14], "torso": N},
                   0.70: {"body.pos": [0, -2, 0], "right_arm": [-80, 0, 70], "left_arm": [-20, 0, -40], "head": [0, 0, 0], "right_leg": [-20, 0, 14], "left_leg": [20, 0, -14], "torso": N},
                   0.85: NB},
    # Ratio: both hands raise the blade overhead, then a hard chop down onto the 7:3 line
    "ratio_chop": {0.00: NB,
                   0.10: {"right_arm": [-175, 10, 0], "left_arm": [-170, -10, 0], "torso": [0, 10, 0], "head": [-15, 0, 0], "body.pos": N, "right_leg": [10, 0, 0], "left_leg": [-10, 0, 0]},
                   0.20: {"right_arm": [-55, -12, 0], "left_arm": [-50, 12, 0], "torso": [0, -8, 0], "head": [12, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [22, 0, 0], "left_leg": [-28, 0, 0]},
                   0.50: {"right_arm": [-52, -12, 0], "left_arm": [-48, 12, 0], "torso": [0, -8, 0], "head": [10, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [22, 0, 0], "left_leg": [-28, 0, 0]},
                   0.75: NB},
    # Inverted Spear: a quick straight thrust
    "spear_thrust": {0.00: NB,
                     0.06: {"right_arm": [-20, 0, 10], "torso": [0, 25, 0], "head": [0, -22, 0], "left_arm": [-40, 0, -10], "body.pos": N, "right_leg": N, "left_leg": N},
                     0.14: {"right_arm": [-92, -4, 0], "torso": [0, -18, 0], "head": [0, 16, 0], "left_arm": [25, 0, -12], "body.pos": [0, -1, 0], "right_leg": [18, 0, 0], "left_leg": [-22, 0, 0]},
                     0.30: {"right_arm": [-90, -4, 0], "torso": [0, -16, 0], "head": [0, 14, 0], "left_arm": [22, 0, -12], "body.pos": [0, -1, 0], "right_leg": [18, 0, 0], "left_leg": [-22, 0, 0]},
                     0.45: NB},
    # Slaughter Demon: a fast backhand slash across the body
    "dagger_slash": {0.00: NB,
                     0.05: {"right_arm": [-100, 60, 0], "torso": [0, 22, 0], "head": [0, -18, 0], "left_arm": [-30, 0, -10], "body.pos": N, "right_leg": N, "left_leg": N},
                     0.13: {"right_arm": [-70, -55, 0], "torso": [0, -24, 0], "head": [0, 18, 0], "left_arm": [10, 0, -14], "body.pos": [0, -1, 0], "right_leg": [12, 0, 0], "left_leg": [-12, 0, 0]},
                     0.32: NB},
})

# ---- Cursed tools, batch 2
STANCE = {"body.pos": [0, -3, 0], "right_arm": [-35, 52, 0], "left_arm": [-18, 22, 0], "torso": [0, 26, 0], "head": [0, -26, 0], "right_leg": [-26, 0, 8], "left_leg": [22, 0, -8]}
DRAWN = {"body.pos": [0, -3, 0], "right_arm": [-95, -78, 0], "left_arm": [-10, 20, -10], "torso": [0, -32, 0], "head": [0, 22, 0], "right_leg": [-42, 0, 0], "left_leg": [36, 0, 0]}
HASSO = {"body.pos": [0, -1, 0], "right_arm": [-150, -25, 0], "left_arm": [-140, 35, 0], "torso": [0, 20, 0], "head": [0, -16, 0], "right_leg": [-14, 0, 6], "left_leg": [14, 0, -6]}
ANIMS.update({
    "quickdraw_stance": {0.00: NB, 0.15: STANCE, 2.80: STANCE, 3.00: NB},
    "quickdraw_cut": {0.00: STANCE, 0.05: DRAWN, 0.40: DRAWN, 0.60: NB},
    "chain_throw": {0.00: NB,
                    0.12: {"right_arm": [-170, 0, 30], "left_arm": [-20, 0, -14], "torso": [0, 25, 0], "head": [0, -18, 0], "body.pos": N, "right_leg": [10, 0, 0], "left_leg": [-10, 0, 0]},
                    0.24: {"right_arm": [-80, -10, 0], "left_arm": [20, 0, -14], "torso": [0, -20, 0], "head": [0, 15, 0], "body.pos": [0, -1, 0], "right_leg": [18, 0, 0], "left_leg": [-22, 0, 0]},
                    0.55: NB},
    "dragon_release": {0.00: NB,
                       0.10: {"right_arm": [-168, 10, 0], "left_arm": [-162, -10, 0], "torso": [0, 0, 0], "head": [-15, 0, 0], "body.pos": N, "right_leg": [8, 0, 0], "left_leg": [-8, 0, 0]},
                       0.22: {"right_arm": [-48, -8, 0], "left_arm": [-44, 8, 0], "torso": [0, -6, 0], "head": [14, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [24, 0, 0], "left_leg": [-30, 0, 0]},
                       0.42: {"right_arm": [-46, -8, 0], "left_arm": [-42, 8, 0], "torso": [0, -6, 0], "head": [12, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [24, 0, 0], "left_leg": [-30, 0, 0]},
                       0.60: NB},
    "dragon_parry": {0.00: NB,
                     0.04: {"right_arm": [-95, -45, 0], "left_arm": [-90, 40, 0], "torso": [0, 15, 0], "head": [0, -10, 0], "body.pos": [0, -1, 0], "right_leg": [-10, 0, 0], "left_leg": [12, 0, 0]},
                     0.10: {"right_arm": [-128, 38, 34], "left_arm": [-36, 10, -22], "torso": [0, -26, 0], "head": [0, 16, 0], "body.pos": [0, -1.5, 0], "right_leg": [-22, 0, 0], "left_leg": [22, 0, 0]},
                     0.30: {"right_arm": [-122, 34, 30], "left_arm": [-34, 10, -20], "torso": [0, -22, 0], "head": [0, 14, 0], "body.pos": [0, -1.5, 0], "right_leg": [-20, 0, 0], "left_leg": [20, 0, 0]},
                     0.50: NB},
    "doll_strike_a": {0.00: {"right_arm": [-75, 12, 0], "left_arm": [-150, -12, 0], "torso": [0, 8, 0], "head": [8, 0, 0], "body.pos": N, "right_leg": N, "left_leg": N},
                      0.06: {"right_arm": [-78, 12, 0], "left_arm": [-172, -6, 0], "torso": [0, 12, 0], "head": [2, 0, 0], "body.pos": N, "right_leg": N, "left_leg": N},
                      0.12: {"right_arm": [-70, 14, 0], "left_arm": [-70, -24, 0], "torso": [0, -6, 0], "head": [18, 0, 0], "body.pos": [0, -1, 0], "right_leg": [6, 0, 0], "left_leg": [-6, 0, 0]},
                      0.30: NB},
    "doll_strike_b": {0.00: {"right_arm": [-75, 12, 0], "left_arm": [-150, -12, 0], "torso": [0, -8, 0], "head": [8, 0, 0], "body.pos": N, "right_leg": N, "left_leg": N},
                      0.06: {"right_arm": [-80, 18, 0], "left_arm": [-165, -30, -14], "torso": [0, 16, 0], "head": [4, -6, 0], "body.pos": N, "right_leg": N, "left_leg": N},
                      0.12: {"right_arm": [-72, 10, 0], "left_arm": [-74, -14, 0], "torso": [0, -10, 0], "head": [18, 4, 0], "body.pos": [0, -1, 0], "right_leg": [-6, 0, 0], "left_leg": [6, 0, 0]},
                      0.30: NB},
    "doll_finisher": {0.00: NB,
                      0.14: {"right_arm": [-70, 18, 0], "left_arm": [-178, 4, 8], "torso": [0, 18, 0], "head": [-12, 0, 0], "body.pos": [0, 0.5, 0], "right_leg": [8, 0, 0], "left_leg": [-8, 0, 0]},
                      0.22: {"right_arm": [-62, 16, 0], "left_arm": [-58, -26, 0], "torso": [0, -14, 0], "head": [24, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [-26, 0, 0], "left_leg": [26, 0, 0]},
                      0.50: {"right_arm": [-60, 16, 0], "left_arm": [-56, -24, 0], "torso": [0, -12, 0], "head": [22, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [-24, 0, 0], "left_leg": [24, 0, 0]},
                      0.70: NB},
    "katana_charge": {0.00: NB, 0.30: HASSO, 3.80: HASSO, 4.00: NB},
    "ratio_ready": {0.00: NB,
                    0.18: {"right_arm": [-165, 10, 0], "left_arm": [-160, -10, 0], "torso": [0, 8, 0], "head": [-10, 0, 0], "body.pos": [0, -0.5, 0], "right_leg": [8, 0, 0], "left_leg": [-8, 0, 0]}},
    # ---- batch three
    "staff_discharge": {0.00: NB,
                        0.08: {"right_arm": [-150, -10, 20], "left_arm": [-60, 30, 0], "torso": [0, 20, 0], "head": [0, -15, 0], "body.pos": N, "right_leg": [-8, 0, 0], "left_leg": [10, 0, 0]},
                        0.16: {"right_arm": [-95, -5, 0], "left_arm": [-30, 20, -10], "torso": [0, -25, 0], "head": [8, 15, 0], "body.pos": [0, -1.5, 0], "right_leg": [-28, 0, 0], "left_leg": [24, 0, 0]},
                        0.42: {"right_arm": [-92, -5, 0], "left_arm": [-30, 20, -10], "torso": [0, -22, 0], "head": [8, 14, 0], "body.pos": [0, -1.5, 0], "right_leg": [-26, 0, 0], "left_leg": [22, 0, 0]},
                        0.60: NB},
    "axe_windup": {0.00: NB,
                   0.30: {"right_arm": [-60, 70, 0], "left_arm": [-55, 50, 0], "torso": [0, 55, 0], "head": [0, -45, 0], "body.pos": [0, -2, 0], "right_leg": [-20, 0, 10], "left_leg": [20, 0, -10]}},
    "axe_spin": {0.00: {"right_arm": [-60, 70, 0], "left_arm": [-55, 50, 0], "torso": [0, 55, 0], "head": [0, -45, 0], "body.pos": [0, -2, 0], "right_leg": [-20, 0, 10], "left_leg": [20, 0, -10]},
                 0.06: {"right_arm": [-85, -60, 0], "left_arm": [-80, -40, 0], "torso": [0, -50, 0], "head": [0, 40, 0], "body.pos": [0, -2, 0], "right_leg": [-20, 0, 10], "left_leg": [20, 0, -10]},
                 0.60: {"right_arm": [-85, -60, 0], "left_arm": [-80, -40, 0], "torso": [0, -45, 0], "head": [0, 36, 0], "body.pos": [0, -2, 0], "right_leg": [-20, 0, 10], "left_leg": [20, 0, -10]},
                 0.80: NB},
    "crow_call": {0.00: NB,
                  0.10: {"left_arm": [-160, 0, -20], "right_arm": [-20, 0, 10], "torso": [0, -10, 0], "head": [-10, 0, 0], "body.pos": N, "right_leg": N, "left_leg": N},
                  0.22: {"left_arm": [-95, -20, 0], "right_arm": [-20, 0, 10], "torso": [0, 15, 0], "head": [5, 0, 0], "body.pos": [0, -0.5, 0], "right_leg": [10, 0, 0], "left_leg": [-10, 0, 0]},
                  0.45: {"left_arm": [-93, -20, 0], "right_arm": [-20, 0, 10], "torso": [0, 14, 0], "head": [5, 0, 0], "body.pos": [0, -0.5, 0], "right_leg": [10, 0, 0], "left_leg": [-10, 0, 0]},
                  0.60: NB},
    "rope_lash": {0.00: NB,
                  0.06: {"right_arm": [-165, 10, 25], "left_arm": [-20, 0, -10], "torso": [0, 18, 0], "head": [0, -12, 0], "body.pos": N, "right_leg": N, "left_leg": N},
                  0.14: {"right_arm": [-70, -20, 0], "left_arm": [10, 0, -14], "torso": [0, -22, 0], "head": [6, 14, 0], "body.pos": [0, -1, 0], "right_leg": [-14, 0, 0], "left_leg": [14, 0, 0]},
                  0.45: NB},
    "kamutoke_raise": {0.00: NB,
                       0.35: {"right_arm": [-175, 0, 8], "left_arm": [-25, 0, -18], "torso": N, "head": [-28, 0, 0], "body.pos": [0, -0.5, 0], "right_leg": [0, 0, 6], "left_leg": [0, 0, -6]}},
    "kamutoke_call": {0.00: {"right_arm": [-175, 0, 8], "left_arm": [-25, 0, -18], "torso": N, "head": [-28, 0, 0], "body.pos": [0, -0.5, 0], "right_leg": [0, 0, 6], "left_leg": [0, 0, -6]},
                      0.08: {"right_arm": [-70, -10, 0], "left_arm": [-10, 0, -20], "torso": [0, -6, 0], "head": [18, 0, 0], "body.pos": [0, -2, 0], "right_leg": [-24, 0, 0], "left_leg": [20, 0, 0]},
                      0.50: {"right_arm": [-72, -10, 0], "left_arm": [-10, 0, -20], "torso": [0, -6, 0], "head": [16, 0, 0], "body.pos": [0, -2, 0], "right_leg": [-22, 0, 0], "left_leg": [18, 0, 0]},
                      0.70: NB},
    "rope_unravel": {0.00: NB,
                     0.07: {"right_arm": [-90, 0, 40], "left_arm": [-90, 0, -40], "torso": N, "head": [10, 0, 0], "body.pos": [0, -1, 0], "right_leg": N, "left_leg": N},
                     0.15: {"right_arm": [-70, 0, 75], "left_arm": [-70, 0, -75], "torso": N, "head": [-6, 0, 0], "body.pos": [0, -1, 0], "right_leg": [-8, 0, 0], "left_leg": [8, 0, 0]},
                     0.35: {"right_arm": [-68, 0, 72], "left_arm": [-68, 0, -72], "torso": N, "head": [-6, 0, 0], "body.pos": [0, -1, 0], "right_leg": [-8, 0, 0], "left_leg": [8, 0, 0]},
                     0.50: NB},
    "katana_release": {0.00: HASSO,
                       0.06: {"body.pos": [0, -2, 0], "right_arm": [-60, -42, 0], "left_arm": [-55, 12, 0], "torso": [0, -32, 0], "head": [0, 22, 0], "right_leg": [-30, 0, 0], "left_leg": [28, 0, 0]},
                       0.40: {"body.pos": [0, -2, 0], "right_arm": [-58, -40, 0], "left_arm": [-52, 12, 0], "torso": [0, -30, 0], "head": [0, 20, 0], "right_leg": [-30, 0, 0], "left_leg": [28, 0, 0]},
                       0.60: NB},
    "nail_throw": {0.00: NB,
                   0.06: {"right_arm": [-120, 32, 0], "torso": [0, 18, 0], "head": [0, -14, 0], "left_arm": [-30, 0, -10], "body.pos": N, "right_leg": N, "left_leg": N},
                   0.14: {"right_arm": [-78, -22, 0], "torso": [0, -16, 0], "head": [0, 12, 0], "left_arm": [10, 0, -12], "body.pos": N, "right_leg": [10, 0, 0], "left_leg": [-10, 0, 0]},
                   0.40: NB},
    "hammer_strike": {0.00: NB,
                      0.08: {"right_arm": [-172, 0, 10], "torso": [0, 10, 0], "head": [-10, 0, 0], "left_arm": [-40, 0, -10], "body.pos": N, "right_leg": N, "left_leg": N},
                      0.16: {"right_arm": [-52, 0, 0], "torso": [0, -6, 0], "head": [10, 0, 0], "left_arm": [-20, 0, -10], "body.pos": [0, -1.5, 0], "right_leg": [14, 0, 0], "left_leg": [-16, 0, 0]},
                      0.50: NB},
    # ---- stuns and the Prison Realm
    "stunned": {0.00: NB,
                0.10: {"head": [-20, 0, 0], "torso": [-10, 0, 0], "right_arm": [10, 0, 30], "left_arm": [10, 0, -30], "body.pos": [0, 0, 0], "right_leg": [0, 0, 0], "left_leg": [0, 0, 0]},
                0.35: {"head": [38, 0, 6], "torso": [16, 0, 4], "right_arm": [-12, 0, 10], "left_arm": [-8, 0, -6], "body.pos": [0, -2.2, 0], "right_leg": [-18, 0, 4], "left_leg": [10, 0, -4]}},
    "gate_open": {0.00: NB,
                  0.15: {"right_arm": [-120, -10, 0], "left_arm": [-20, 0, -12], "torso": [0, -12, 0], "head": [-8, 8, 0], "body.pos": [0, -0.5, 0], "right_leg": [-12, 0, 0], "left_leg": [10, 0, 0]},
                  0.35: {"right_arm": [-95, -6, 0], "left_arm": [-30, 10, -14], "torso": [0, -10, 0], "head": [2, 8, 0], "body.pos": [0, -1, 0], "right_leg": [-14, 0, 0], "left_leg": [12, 0, 0]}},
    "gate_seal": {0.00: {"right_arm": [-95, -6, 0], "left_arm": [-30, 10, -14], "torso": [0, -10, 0], "head": [2, 8, 0], "body.pos": [0, -1, 0], "right_leg": [-14, 0, 0], "left_leg": [12, 0, 0]},
                  0.08: {"right_arm": [-150, -10, 10], "left_arm": [-40, 10, -14], "torso": [-6, -6, 0], "head": [-14, 6, 0], "body.pos": [0, 0, 0], "right_leg": [-6, 0, 0], "left_leg": [6, 0, 0]},
                  0.18: {"right_arm": [-40, 10, 0], "left_arm": [-20, 0, -10], "torso": [10, 8, 0], "head": [14, -4, 0], "body.pos": [0, -1.5, 0], "right_leg": [-16, 0, 0], "left_leg": [14, 0, 0]},
                  0.55: {"right_arm": [-38, 10, 0], "left_arm": [-18, 0, -10], "torso": [8, 8, 0], "head": [12, -4, 0], "body.pos": [0, -1.2, 0], "right_leg": [-14, 0, 0], "left_leg": [12, 0, 0]},
                  0.80: NB},
    "break_seal": {0.00: NB,
                   0.25: {"right_arm": [-40, 0, 25], "left_arm": [-40, 0, -25], "torso": [18, 0, 0], "head": [25, 0, 0], "body.pos": [0, -2.5, 0], "right_leg": [-20, 0, 8], "left_leg": [20, 0, -8]},
                   0.40: {"right_arm": [-20, 0, 120], "left_arm": [-20, 0, -120], "torso": [-14, 0, 0], "head": [-30, 0, 0], "body.pos": [0, 0.5, 0], "right_leg": [0, 0, 14], "left_leg": [0, 0, -14]},
                   0.80: {"right_arm": [-18, 0, 115], "left_arm": [-18, 0, -115], "torso": [-12, 0, 0], "head": [-26, 0, 0], "body.pos": [0, 0.5, 0], "right_leg": [0, 0, 12], "left_leg": [0, 0, -12]},
                   1.10: NB},
    "reinforce": {0.00: NB,
                  0.10: {"right_arm": [-70, -35, 0], "left_arm": [-70, 35, 0], "torso": [8, 0, 0], "head": [18, 0, 0], "body.pos": [0, -1.5, 0], "right_leg": [-10, 0, 0], "left_leg": [10, 0, 0]},
                  0.45: {"right_arm": [-62, -42, 0], "left_arm": [-62, 42, 0], "torso": [10, 0, 0], "head": [20, 0, 0], "body.pos": [0, -1.8, 0], "right_leg": [-10, 0, 0], "left_leg": [10, 0, 0]},
                  0.65: NB},
})


def F(**kw):
    """A full frame: neutral everywhere except the bones given (body_pos -> body.pos)."""
    f = dict(NB)
    for k, v in kw.items():
        f["body.pos" if k == "body_pos" else k] = v
    return f


# ---- the last cursed items (and the finger)
ANIMS.update({
    # Inventory Curse: left hand to the stomach, right arm sweeps out and forward, palm up, as the worm uncoils into it
    "worm_open": {0.00: NB,
                  0.15: F(right_arm=[-30, 0, 40], left_arm=[-35, 30, 0], torso=[5, 0, 0], head=[10, 0, 0]),
                  0.40: F(right_arm=[-75, -10, 0], left_arm=[-35, 30, 0], torso=[3, 0, 0], head=[8, 0, 0]),
                  0.70: F(right_arm=[-72, -10, 0], left_arm=[-33, 28, 0], torso=[3, 0, 0], head=[8, 0, 0]),
                  0.90: NB},
    # Veil: the talisman held high in the right hand, a two-finger seal before the chest, chin up for the chant
    "veil_raise": {0.00: NB,
                   0.15: F(right_arm=[-170, 0, 10], left_arm=[-80, 40, 0], head=[-15, 0, 0], torso=[-3, 0, 0]),
                   1.10: F(right_arm=[-168, 0, 8], left_arm=[-78, 38, 0], head=[-12, 0, 0], torso=[-3, 0, 0]),
                   1.40: NB},
    # Blindfold: both hands behind the head, tying the knot
    "blindfold_tie": {0.00: NB,
                      0.20: F(right_arm=[-160, 0, 50], left_arm=[-160, 0, -50], head=[8, 0, 0]),
                      0.50: F(right_arm=[-152, 0, 38], left_arm=[-152, 0, -38], head=[10, 0, 0]),
                      0.80: F(right_arm=[-155, 0, 42], left_arm=[-155, 0, -42], head=[8, 0, 0]),
                      1.00: NB},
    # Maki's glasses: a hand to the face, pushing them up the bridge of the nose
    "glasses_on": {0.00: NB,
                   0.15: F(right_arm=[-120, -30, 0], head=[5, 0, 0]),
                   0.40: F(right_arm=[-112, -36, 0], head=[3, 0, 0]),
                   0.60: F(right_arm=[-115, -32, 0], head=[3, 0, 0]),
                   0.80: NB},
    # Throat medicine: bottle to the lips, head tipped back
    "medicine_drink": {0.00: NB,
                       0.15: F(right_arm=[-110, -25, 0], head=[-10, 0, 0]),
                       0.30: F(right_arm=[-140, -20, 0], head=[-30, 0, 0]),
                       1.00: F(right_arm=[-138, -20, 0], head=[-28, 0, 0]),
                       1.20: NB},
    # Sukuna's finger: hand to the mouth, a long moment, then the head snaps back and the body jolts as it goes down
    "finger_eat": {0.00: NB,
                   0.20: F(right_arm=[-115, -25, 0], head=[5, 0, 0]),
                   0.40: F(right_arm=[-122, -28, 0], head=[-10, 0, 0]),
                   1.80: F(right_arm=[-120, -28, 0], head=[-12, 0, 0]),
                   2.00: F(right_arm=[-20, 0, 40], left_arm=[-20, 0, -40], head=[-35, 0, 0], torso=[-10, 0, 0], body_pos=[0, -0.5, 0]),
                   2.40: NB},
    # Riding the broom: astride the handle, legs hanging, leaning forward with both hands gripping it in front
    "broom_ride": {0.00: NB,
                   0.20: F(right_leg=[-25, 0, 10], left_leg=[-25, 0, -10], right_arm=[-45, -15, 0], left_arm=[-45, 15, 0], torso=[18, 0, 0], head=[-18, 0, 0])},
    # Ten Shadows hand sign: both hands brought together in front of the chest, fingers interlocked into an animal's shape
    "shadow_sign": {0.00: NB,
                    0.12: F(right_arm=[-75, -42, 0], left_arm=[-75, 42, 0], head=[8, 0, 0], torso=[3, 0, 0]),
                    0.55: F(right_arm=[-78, -44, 0], left_arm=[-78, 44, 0], head=[10, 0, 0], torso=[3, 0, 0]),
                    0.80: NB},
    # Hanging from Nue's talons: arms straight up, legs trailing a little behind
    # Cursed Speech, aimed: a breath drawn in (chest up, head back), then the word driven at the target -
    # head thrust forward, the right arm snapping out to point, weight onto the front foot; a beat held, then recover
    "speech": {0.00: NB,
               0.12: F(head=[-14, 0, 0], torso=[-7, 0, 0], right_arm=[18, 0, 12], left_arm=[18, 0, -12], body_pos=[0, 0.3, 0]),
               0.22: F(head=[18, 0, 0], torso=[9, -6, 0], right_arm=[-92, -6, 0], left_arm=[24, 0, -16], right_leg=[-16, 0, 0], left_leg=[14, 0, 0], body_pos=[0, -0.4, 0]),
               0.30: F(head=[15, 0, 0], torso=[7, -5, 0], right_arm=[-96, -4, 0], left_arm=[22, 0, -14], right_leg=[-14, 0, 0], left_leg=[12, 0, 0], body_pos=[0, -0.3, 0]),
               0.62: F(head=[12, 0, 0], torso=[6, -4, 0], right_arm=[-88, -6, 0], left_arm=[20, 0, -14], right_leg=[-12, 0, 0], left_leg=[10, 0, 0], body_pos=[0, -0.2, 0]),
               0.95: NB},
    # Cursed Speech, to everyone ahead: a deep breath, then both arms swept out wide as the word rolls out like a wave
    "speech_area": {0.00: NB,
                    0.14: F(head=[-16, 0, 0], torso=[-9, 0, 0], right_arm=[-30, 30, 20], left_arm=[-30, -30, -20], body_pos=[0, 0.3, 0]),
                    0.26: F(head=[16, 0, 0], torso=[10, 0, 0], right_arm=[-70, -40, 60], left_arm=[-70, 40, -60], right_leg=[0, 0, 10], left_leg=[0, 0, -10], body_pos=[0, -0.5, 0]),
                    0.40: F(head=[14, 0, 0], torso=[9, 0, 0], right_arm=[-60, 10, 85], left_arm=[-60, -10, -85], right_leg=[0, 0, 10], left_leg=[0, 0, -10], body_pos=[0, -0.4, 0]),
                    0.70: F(head=[10, 0, 0], torso=[6, 0, 0], right_arm=[-45, 10, 70], left_arm=[-45, -10, -70], right_leg=[0, 0, 8], left_leg=[0, 0, -8], body_pos=[0, -0.2, 0]),
                    1.00: NB},
    # Cursed Speech, the heavy words: the left hand clutching the throat, bent forward, the right arm thrust out, shaking
    "speech_heavy": {0.00: NB,
                     0.15: F(head=[-20, 0, 0], torso=[-10, 0, 0], left_arm=[-120, 30, 0], right_arm=[10, 0, 14], body_pos=[0, 0.3, 0]),
                     0.28: F(head=[24, 0, 0], torso=[18, 4, 0], left_arm=[-118, 34, 0], right_arm=[-100, -8, 6], right_leg=[-20, 0, 0], left_leg=[18, 0, 0], body_pos=[0, -0.8, 0]),
                     0.36: F(head=[22, 3, 0], torso=[17, 6, 0], left_arm=[-116, 36, 0], right_arm=[-104, -4, 8], right_leg=[-20, 0, 0], left_leg=[18, 0, 0], body_pos=[0, -0.8, 0]),
                     0.44: F(head=[25, -3, 0], torso=[19, 2, 0], left_arm=[-120, 32, 0], right_arm=[-98, -10, 4], right_leg=[-20, 0, 0], left_leg=[18, 0, 0], body_pos=[0, -0.8, 0]),
                     0.52: F(head=[22, 3, 0], torso=[17, 6, 0], left_arm=[-116, 36, 0], right_arm=[-104, -4, 8], right_leg=[-20, 0, 0], left_leg=[18, 0, 0], body_pos=[0, -0.8, 0]),
                     0.85: F(head=[30, 0, 0], torso=[24, 0, 0], left_arm=[-125, 30, 0], right_arm=[-20, 0, 10], right_leg=[-10, 0, 0], left_leg=[10, 0, 0], body_pos=[0, -1.0, 0]),
                     1.25: NB},
    # Coughing: doubled over, a hand at the mouth, the body jerking with each cough, the other hand braced on a knee
    "cough": {0.00: NB,
              0.08: F(right_arm=[-118, -32, 0], left_arm=[-30, 0, -10], head=[26, 0, 0], torso=[20, 0, 0], body_pos=[0, -0.6, 0]),
              0.20: F(right_arm=[-112, -28, 0], left_arm=[-28, 0, -10], head=[12, 0, 0], torso=[10, 0, 0], body_pos=[0, -0.2, 0]),
              0.30: F(right_arm=[-118, -32, 0], left_arm=[-32, 0, -10], head=[28, 0, 0], torso=[22, 0, 0], body_pos=[0, -0.7, 0]),
              0.44: F(right_arm=[-112, -28, 0], left_arm=[-28, 0, -10], head=[12, 0, 0], torso=[10, 0, 0], body_pos=[0, -0.2, 0]),
              0.54: F(right_arm=[-118, -32, 0], left_arm=[-34, 0, -10], head=[30, 0, 0], torso=[24, 0, 0], body_pos=[0, -0.8, 0]),
              0.75: F(right_arm=[-100, -26, 0], left_arm=[-20, 0, -8], head=[14, 0, 0], torso=[12, 0, 0], body_pos=[0, -0.3, 0]),
              1.10: NB},
    # Boogie Woogie: the arms flung wide and a little back (chest open, a dip at the knees), then slammed together in
    # front of the chest, the whole body snapping into it; a beat held on the clap, then the hands part
    "clap": {0.00: NB,
             0.07: F(right_arm=[-60, 50, 25], left_arm=[-60, -50, -25], torso=[-6, 0, 0], head=[-6, 0, 0], right_leg=[6, 0, 6], left_leg=[-6, 0, -6], body_pos=[0, -0.4, 0]),
             0.12: F(right_arm=[-84, -30, 0], left_arm=[-84, 30, 0], torso=[8, 0, 0], head=[8, 0, 0], right_leg=[10, 0, 8], left_leg=[-10, 0, -8], body_pos=[0, -0.9, 0]),
             0.16: F(right_arm=[-82, -34, 0], left_arm=[-82, 34, 0], torso=[6, 0, 0], head=[6, 0, 0], right_leg=[10, 0, 8], left_leg=[-10, 0, -8], body_pos=[0, -0.8, 0]),
             0.34: F(right_arm=[-80, -32, 0], left_arm=[-80, 32, 0], torso=[4, 0, 0], head=[4, 0, 0], right_leg=[6, 0, 6], left_leg=[-6, 0, -6], body_pos=[0, -0.5, 0]),
             0.60: NB},
    # Piercing Blood: a step into a side-on stance, palms pressed together and pointed at the target (held until it fires)
    "blood_compress": {0.00: NB,
                       0.10: F(right_arm=[-70, -40, 0], left_arm=[-70, 40, 0], torso=[0, 14, 0], head=[0, -10, 0], right_leg=[14, 0, 4], left_leg=[-16, 0, -4], body_pos=[0, -0.6, 0]),
                       0.20: F(right_arm=[-88, -30, 0], left_arm=[-88, 30, 0], torso=[2, 18, 0], head=[2, -14, 0], right_leg=[16, 0, 4], left_leg=[-18, 0, -4], body_pos=[0, -0.9, 0])},
    # ...and the release: the hands kick up and back with the recoil, the body rocking back a step before settling
    "blood_fire": {0.00: F(right_arm=[-88, -30, 0], left_arm=[-88, 30, 0], torso=[2, 18, 0], head=[2, -14, 0], right_leg=[16, 0, 4], left_leg=[-18, 0, -4], body_pos=[0, -0.9, 0]),
                   0.04: F(right_arm=[-118, -14, 0], left_arm=[-118, 14, 0], torso=[-12, 10, 0], head=[-10, -8, 0], right_leg=[22, 0, 4], left_leg=[-8, 0, -4], body_pos=[0, -0.4, 1.2]),
                   0.18: F(right_arm=[-104, -18, 0], left_arm=[-104, 18, 0], torso=[-8, 10, 0], head=[-6, -8, 0], right_leg=[18, 0, 4], left_leg=[-12, 0, -4], body_pos=[0, -0.5, 0.8]),
                   0.45: F(right_arm=[-70, -20, 0], left_arm=[-60, 20, 0], torso=[0, 6, 0], right_leg=[8, 0, 2], left_leg=[-8, 0, -2], body_pos=[0, -0.2, 0.3]),
                   0.80: NB},
    # Supernova: hunched, arms crossed tight over the chest as the orbs gather, then everything thrown open as they burst
    "supernova": {0.00: NB,
                  0.18: F(right_arm=[-100, -60, 0], left_arm=[-100, 60, 0], torso=[22, 0, 0], head=[24, 0, 0], right_leg=[-20, 0, 6], left_leg=[-20, 0, -6], body_pos=[0, -1.6, 0]),
                  0.70: F(right_arm=[-104, -64, 0], left_arm=[-104, 64, 0], torso=[26, 0, 0], head=[26, 0, 0], right_leg=[-24, 0, 6], left_leg=[-24, 0, -6], body_pos=[0, -1.8, 0]),
                  0.82: F(right_arm=[-30, 20, 110], left_arm=[-30, -20, -110], torso=[-14, 0, 0], head=[-24, 0, 0], right_leg=[0, 0, 16], left_leg=[0, 0, -16], body_pos=[0, 0.4, 0]),
                  1.05: F(right_arm=[-36, 16, 100], left_arm=[-36, -16, -100], torso=[-10, 0, 0], head=[-16, 0, 0], right_leg=[0, 0, 12], left_leg=[0, 0, -12], body_pos=[0, 0.2, 0]),
                  1.45: NB},
    # Flowing Red Scale: fists pulled into the chest, curled over as the blood is forced through, then a flex outward,
    # head thrown back
    "red_scale": {0.00: NB,
                  0.15: F(right_arm=[-70, -50, 0], left_arm=[-70, 50, 0], torso=[20, 0, 0], head=[24, 0, 0], right_leg=[-10, 0, 8], left_leg=[-10, 0, -8], body_pos=[0, -1.0, 0]),
                  0.55: F(right_arm=[-74, -54, 0], left_arm=[-74, 54, 0], torso=[24, 0, 0], head=[28, 0, 0], right_leg=[-14, 0, 8], left_leg=[-14, 0, -8], body_pos=[0, -1.2, 0]),
                  0.70: F(right_arm=[-20, 0, 50], left_arm=[-20, 0, -50], torso=[-10, 0, 0], head=[-28, 0, 0], right_leg=[0, 0, 12], left_leg=[0, 0, -12], body_pos=[0, 0.2, 0]),
                  1.05: F(right_arm=[-24, 0, 44], left_arm=[-24, 0, -44], torso=[-6, 0, 0], head=[-16, 0, 0], right_leg=[0, 0, 10], left_leg=[0, 0, -10]),
                  1.40: NB},
    # Absorbing a curse: the right hand reaches out, fingers spread, pulling as the curse shrinks toward it; then the
    # hand comes back to the mouth and the head tips back to swallow
    "spirit_absorb": {0.00: NB,
                      0.10: F(right_arm=[-95, -8, 0], left_arm=[10, 0, -12], torso=[4, -10, 0], head=[6, 8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0]),
                      0.40: F(right_arm=[-88, -12, 0], left_arm=[12, 0, -14], torso=[-2, -6, 0], head=[2, 6, 0], right_leg=[-6, 0, 0], left_leg=[6, 0, 0], body_pos=[0, 0, 0.5]),
                      0.70: F(right_arm=[-100, -20, 0], left_arm=[10, 0, -10], torso=[-2, -4, 0], head=[0, 4, 0], body_pos=[0, 0, 0.8]),
                      0.85: F(right_arm=[-128, -30, 0], left_arm=[8, 0, -8], head=[-14, 0, 0], torso=[-4, 0, 0]),
                      1.05: F(right_arm=[-120, -28, 0], left_arm=[8, 0, -8], head=[-26, 0, 0], torso=[-6, 0, 0]),
                      1.20: F(right_arm=[-60, -10, 0], head=[6, 0, 0], torso=[4, 0, 0]),
                      1.50: NB},
    # Releasing one: the left hand at the chest, the right arm swung out and down, palm open, as the rift opens before you
    "spirit_release": {0.00: NB,
                       0.12: F(right_arm=[-40, 30, 20], left_arm=[-70, 40, 0], torso=[0, 14, 0], head=[0, -10, 0]),
                       0.26: F(right_arm=[-75, -30, 30], left_arm=[-72, 42, 0], torso=[4, -12, 0], head=[6, 10, 0], right_leg=[-12, 0, 0], left_leg=[10, 0, 0], body_pos=[0, -0.4, 0]),
                       0.60: F(right_arm=[-70, -34, 26], left_arm=[-70, 40, 0], torso=[3, -10, 0], head=[4, 8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0], body_pos=[0, -0.3, 0]),
                       0.95: NB},
    # Maximum: Uzumaki: both palms thrust forward, one over the other, braced, while the spiral gathers (held)...
    "uzumaki": {0.00: NB,
                0.20: F(right_arm=[-90, -20, 0], left_arm=[-80, 25, 0], torso=[2, 10, 0], head=[0, -8, 0], right_leg=[18, 0, 6], left_leg=[-20, 0, -6], body_pos=[0, -1.0, 0]),
                0.50: F(right_arm=[-94, -18, 0], left_arm=[-84, 22, 0], torso=[3, 12, 0], head=[2, -10, 0], right_leg=[20, 0, 6], left_leg=[-22, 0, -6], body_pos=[0, -1.2, 0])},
    # ...and the release: thrown back by it
    "uzumaki_fire": {0.00: F(right_arm=[-94, -18, 0], left_arm=[-84, 22, 0], torso=[3, 12, 0], head=[2, -10, 0], right_leg=[20, 0, 6], left_leg=[-22, 0, -6], body_pos=[0, -1.2, 0]),
                     0.06: F(right_arm=[-130, -10, 0], left_arm=[-125, 12, 0], torso=[-16, 8, 0], head=[-14, -6, 0], right_leg=[26, 0, 6], left_leg=[-6, 0, -6], body_pos=[0, -0.6, 1.8]),
                     0.35: F(right_arm=[-110, -14, 0], left_arm=[-104, 16, 0], torso=[-10, 6, 0], head=[-8, -4, 0], right_leg=[20, 0, 4], left_leg=[-10, 0, -4], body_pos=[0, -0.8, 1.2]),
                     0.90: NB},
    # Soul Touch: a quick step in and an open palm pressed flat against them
    "soul_touch": {0.00: NB,
                   0.08: F(right_arm=[-60, 10, 10], torso=[0, 18, 0], head=[0, -10, 0], right_leg=[-12, 0, 0], left_leg=[10, 0, 0]),
                   0.16: F(right_arm=[-92, -6, 0], left_arm=[14, 0, -10], torso=[6, -14, 0], head=[4, 10, 0], right_leg=[-22, 0, 0], left_leg=[16, 0, 0], body_pos=[0, -0.6, 0]),
                   0.42: F(right_arm=[-90, -4, 0], left_arm=[12, 0, -10], torso=[5, -12, 0], head=[6, 8, 0], right_leg=[-20, 0, 0], left_leg=[14, 0, 0], body_pos=[0, -0.5, 0]),
                   0.75: NB},
    # Reshaping your own soul: a hand flat on the chest, the head tipping back as the body knits
    "soul_heal": {0.00: NB,
                  0.20: F(right_arm=[-70, -50, 0], left_arm=[-30, 0, -30], head=[-24, 0, 0], torso=[-6, 0, 0]),
                  0.80: F(right_arm=[-72, -52, 0], left_arm=[-32, 0, -34], head=[-30, 0, 0], torso=[-8, 0, 0]),
                  1.10: NB},
    # Body Repel: curled tight, then everything thrown outward as the spikes burst
    "body_repel": {0.00: NB,
                   0.10: F(right_arm=[-40, -50, 0], left_arm=[-40, 50, 0], torso=[24, 0, 0], head=[26, 0, 0], right_leg=[-24, 0, 6], left_leg=[-24, 0, -6], body_pos=[0, -1.8, 0]),
                   0.18: F(right_arm=[-30, 20, 100], left_arm=[-30, -20, -100], torso=[-16, 0, 0], head=[-24, 0, 0], right_leg=[0, 0, 20], left_leg=[0, 0, -20], body_pos=[0, 0.5, 0]),
                   0.45: F(right_arm=[-30, 16, 92], left_arm=[-30, -16, -92], torso=[-12, 0, 0], head=[-18, 0, 0], right_leg=[0, 0, 16], left_leg=[0, 0, -16]),
                   0.85: NB},
    # Projection: bent low, arms trailing, the body tipped hard into the run (held for the dash)
    "proj_dash": {0.00: NB,
                  0.08: F(right_arm=[45, 0, 10], left_arm=[45, 0, -10], torso=[34, 0, 0], head=[-30, 0, 0], right_leg=[-40, 0, 0], left_leg=[30, 0, 0], body_pos=[0, -1.5, 0])},
    # Frame touch: thumbs and fingers framing the target like a camera, then a snap of the fingers
    "proj_frame": {0.00: NB,
                   0.12: F(right_arm=[-95, -30, 0], left_arm=[-95, 30, 0], head=[4, 0, 0]),
                   0.40: F(right_arm=[-96, -26, 0], left_arm=[-96, 26, 0], head=[4, 0, 0]),
                   0.48: F(right_arm=[-110, -10, 0], left_arm=[-60, 30, 0], head=[0, 0, 0]),
                   0.75: NB},
    # Ember Insects: a flick of the hand outward, like scattering seeds
    "ember_flick": {0.00: NB,
                    0.10: F(right_arm=[-40, 40, 0], torso=[0, 16, 0], head=[0, -10, 0]),
                    0.20: F(right_arm=[-100, -20, 0], torso=[0, -14, 0], head=[0, 10, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0]),
                    0.55: NB},
    # Eruption: a stamp of the foot, the hand raised palm-up as the ground answers
    "eruption": {0.00: NB,
                 0.12: F(right_leg=[-40, 0, 0], right_arm=[-20, 0, 20], torso=[-6, 0, 0], body_pos=[0, 0.5, 0]),
                 0.22: F(right_leg=[10, 0, 0], right_arm=[-140, -10, 20], left_arm=[10, 0, -20], torso=[8, 0, 0], head=[-14, 0, 0], body_pos=[0, -0.8, 0]),
                 0.70: F(right_leg=[6, 0, 0], right_arm=[-150, -10, 16], left_arm=[10, 0, -18], torso=[4, 0, 0], head=[-18, 0, 0], body_pos=[0, -0.5, 0]),
                 1.00: NB},
    # Flame Wave: both palms driven forward, braced against the force of it
    "flame_wave": {0.00: NB,
                   0.10: F(right_arm=[-60, 20, 0], left_arm=[-60, -20, 0], torso=[-8, 0, 0], head=[-6, 0, 0], body_pos=[0, 0, -0.5]),
                   0.20: F(right_arm=[-92, -12, 0], left_arm=[-92, 12, 0], torso=[10, 0, 0], head=[6, 0, 0], right_leg=[-18, 0, 0], left_leg=[16, 0, 0], body_pos=[0, -0.8, 0]),
                   0.70: F(right_arm=[-90, -10, 0], left_arm=[-90, 10, 0], torso=[8, 0, 0], head=[4, 0, 0], right_leg=[-16, 0, 0], left_leg=[14, 0, 0], body_pos=[0, -0.6, 0]),
                   1.00: NB},
    # Maximum: Meteor: the right arm raised high to the sky, held, then brought down hard
    "meteor": {0.00: NB,
               0.25: F(right_arm=[-175, 0, 10], left_arm=[-20, 0, -30], head=[-34, 0, 0], torso=[-8, 0, 0]),
               1.30: F(right_arm=[-178, 0, 8], left_arm=[-22, 0, -32], head=[-36, 0, 0], torso=[-8, 0, 0]),
               1.55: F(right_arm=[-40, 0, 10], left_arm=[10, 0, -20], head=[10, 0, 0], torso=[14, 0, 0], right_leg=[-14, 0, 0], left_leg=[12, 0, 0], body_pos=[0, -0.6, 0]),
               2.00: NB},
    # Frost Calm: a slow sweep of the arm across the front, breath steaming out
    "frost_wave": {0.00: NB,
                   0.15: F(right_arm=[-80, 50, 0], torso=[0, 20, 0], head=[0, -10, 0]),
                   0.45: F(right_arm=[-85, -50, 0], torso=[0, -20, 0], head=[0, 12, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0]),
                   0.80: NB},
    # Ice Spikes: down on one knee, a palm slapped flat on the ground
    "ice_spikes": {0.00: NB,
                   0.12: F(right_arm=[-140, -10, 0], torso=[4, 0, 0], head=[-6, 0, 0]),
                   0.24: F(right_arm=[-60, -10, 0], left_arm=[-20, 0, -14], torso=[38, 0, 0], head=[20, 0, 0], right_leg=[-70, 0, 0], left_leg=[40, 0, 0], body_pos=[0, -4, 0]),
                   0.70: F(right_arm=[-58, -10, 0], left_arm=[-20, 0, -14], torso=[36, 0, 0], head=[16, 0, 0], right_leg=[-68, 0, 0], left_leg=[38, 0, 0], body_pos=[0, -3.8, 0]),
                   1.05: NB},
    # Encase: the arm thrust out, then the fist clenched shut as the ice closes
    "encase": {0.00: NB,
               0.12: F(right_arm=[-95, -6, 0], left_arm=[10, 0, -10], torso=[0, -10, 0], head=[0, 8, 0], right_leg=[-12, 0, 0], left_leg=[10, 0, 0]),
               0.30: F(right_arm=[-92, -10, 4], left_arm=[10, 0, -10], torso=[2, -10, 0], head=[2, 8, 0], right_leg=[-12, 0, 0], left_leg=[10, 0, 0], body_pos=[0, -0.3, 0]),
               0.40: F(right_arm=[-86, -14, 8], left_arm=[10, 0, -10], torso=[4, -12, 0], head=[4, 10, 0], right_leg=[-12, 0, 0], left_leg=[10, 0, 0], body_pos=[0, -0.4, 0]),
               0.80: NB},
    "nue_hang": {0.00: NB,
                 0.25: F(right_arm=[-175, 0, -8], left_arm=[-175, 0, 8], right_leg=[12, 0, 4], left_leg=[18, 0, -4], head=[-12, 0, 0], torso=[4, 0, 0])},
})


# ---------------------------------------------------------------- weapon motion, second pass
# Melee combos for every cursed weapon (they used to swing with the plain vanilla arm), and the tool abilities redone
# with real anticipation -> strike -> follow-through -> settle. "lean" tips the whole body forward (degrees, + = forward),
# "spin" turns it round (degrees so far); both are written to LeanData.java for PlayerLean.
def W(**kw):
    f = F(**{k: v for k, v in kw.items() if k not in ("lean", "spin")})
    if "lean" in kw: f["_lean"] = kw["lean"]
    if "spin" in kw: f["_spin"] = kw["spin"]
    return f

def timescale(anim, k):
    return {round(t * k, 3): f for t, f in anim.items()}

NBL = W(lean=0, spin=0)

# -- one-handed blade (katanas, Nanami's blade): forehand diagonal / rising backhand / overhead finisher
ANIMS.update({
    "blade_a": {0.00: NBL,
        0.07: W(right_arm=[-152, 42, 22], left_arm=[-38, -12, -22], torso=[-2, 30, 0], head=[2, -26, 0], body_pos=[0, 0.4, 0], right_leg=[8, 0, 4], left_leg=[-6, 0, -4], lean=-6),
        0.13: W(right_arm=[-62, -58, 0], left_arm=[12, 0, -26], torso=[6, -32, 0], head=[0, 26, 0], body_pos=[0, -2, 0], right_leg=[24, 0, 0], left_leg=[-30, 0, 0], lean=14),
        0.20: W(right_arm=[-34, -78, -12], left_arm=[18, 0, -30], torso=[8, -40, 0], head=[2, 32, 0], body_pos=[0, -2.4, 0], right_leg=[26, 0, 0], left_leg=[-32, 0, 0], lean=17),
        0.34: W(right_arm=[-46, -54, 0], left_arm=[10, 0, -22], torso=[4, -24, 0], head=[0, 18, 0], body_pos=[0, -1.4, 0], right_leg=[16, 0, 0], left_leg=[-20, 0, 0], lean=8),
        0.56: NBL},
    "blade_b": {0.00: NBL,
        0.06: W(right_arm=[-46, -72, -6], left_arm=[-24, 4, -16], torso=[4, -32, 0], head=[0, 26, 0], body_pos=[0, -1.6, 0], right_leg=[14, 0, 0], left_leg=[-16, 0, 0], lean=8),
        0.12: W(right_arm=[-138, 48, 24], left_arm=[8, 0, -34], torso=[-4, 30, 0], head=[-6, -22, 0], body_pos=[0, 0.2, 0], right_leg=[-18, 0, 0], left_leg=[16, 0, 0], lean=2),
        0.19: W(right_arm=[-162, 62, 32], left_arm=[14, 0, -40], torso=[-7, 38, 0], head=[-10, -28, 0], body_pos=[0, 0.5, 0], right_leg=[-20, 0, 0], left_leg=[18, 0, 0], lean=-4),
        0.32: W(right_arm=[-120, 36, 16], left_arm=[6, 0, -24], torso=[-3, 20, 0], head=[-4, -14, 0], body_pos=[0, 0, 0], right_leg=[-10, 0, 0], left_leg=[10, 0, 0], lean=0),
        0.52: NBL},
    "blade_c": {0.00: NBL,
        0.10: W(right_arm=[-176, 8, 6], left_arm=[-168, -8, -6], torso=[-8, 6, 0], head=[-18, 0, 0], body_pos=[0, 0.8, 0], right_leg=[6, 0, 0], left_leg=[-8, 0, 0], lean=-10),
        0.17: W(right_arm=[-50, -10, 0], left_arm=[-46, 10, 0], torso=[10, -6, 0], head=[16, 0, 0], body_pos=[0, -3, 0], right_leg=[26, 0, 0], left_leg=[-34, 0, 0], lean=24),
        0.24: W(right_arm=[-30, -12, 0], left_arm=[-28, 12, 0], torso=[14, -6, 0], head=[20, 0, 0], body_pos=[0, -3.4, 0], right_leg=[28, 0, 0], left_leg=[-36, 0, 0], lean=28),
        0.46: W(right_arm=[-40, -10, 0], left_arm=[-36, 10, 0], torso=[10, -4, 0], head=[14, 0, 0], body_pos=[0, -2.8, 0], right_leg=[24, 0, 0], left_leg=[-30, 0, 0], lean=20),
        0.70: NBL},
})
# -- dagger (Slaughter Demon): the same cuts, much faster and tighter, ending in a reverse-grip stab
ANIMS.update({
    "dagger_a": timescale(ANIMS["blade_a"], 0.7),
    "dagger_b": timescale(ANIMS["blade_b"], 0.7),
    "dagger_c": {0.00: NBL,
        0.05: W(right_arm=[-40, 30, 10], left_arm=[-60, 20, -10], torso=[0, 26, 0], head=[0, -22, 0], body_pos=[0, -0.6, 0], right_leg=[10, 0, 0], left_leg=[-10, 0, 0], lean=-4),
        0.10: W(right_arm=[-96, -6, 0], left_arm=[20, 0, -16], torso=[4, -26, 0], head=[2, 20, 0], body_pos=[0, -2.2, 0], right_leg=[26, 0, 0], left_leg=[-34, 0, 0], lean=20),
        0.16: W(right_arm=[-100, -8, 0], left_arm=[24, 0, -18], torso=[6, -30, 0], head=[4, 22, 0], body_pos=[0, -2.6, 0], right_leg=[28, 0, 0], left_leg=[-36, 0, 0], lean=22),
        0.26: W(right_arm=[-80, -6, 0], left_arm=[12, 0, -12], torso=[2, -16, 0], head=[0, 12, 0], body_pos=[0, -1.4, 0], right_leg=[16, 0, 0], left_leg=[-20, 0, 0], lean=10),
        0.42: NBL},
})
# -- staff (Playful Cloud, Kashimo's staff): two-hand sweep / full spinning backswing / overhead slam
ANIMS.update({
    "staff_a": {0.00: NBL,
        0.08: W(right_arm=[-64, 72, 0], left_arm=[-58, 48, 0], torso=[0, 50, 0], head=[0, -40, 0], body_pos=[0, -1.4, 0], right_leg=[-16, 0, 10], left_leg=[16, 0, -10], lean=-2),
        0.15: W(right_arm=[-84, -58, 0], left_arm=[-80, -40, 0], torso=[2, -46, 0], head=[0, 36, 0], body_pos=[0, -2, 0], right_leg=[18, 0, 6], left_leg=[-22, 0, -6], lean=10),
        0.23: W(right_arm=[-80, -78, -10], left_arm=[-74, -58, -8], torso=[4, -56, 0], head=[0, 42, 0], body_pos=[0, -2.2, 0], right_leg=[20, 0, 6], left_leg=[-24, 0, -6], lean=12),
        0.38: W(right_arm=[-70, -40, 0], left_arm=[-66, -26, 0], torso=[2, -28, 0], head=[0, 22, 0], body_pos=[0, -1.2, 0], right_leg=[12, 0, 4], left_leg=[-14, 0, -4], lean=6),
        0.60: NBL},
    "staff_b": {0.00: NBL,
        0.06: W(right_arm=[-80, -60, 0], left_arm=[-74, -44, 0], torso=[0, -40, 0], head=[0, 30, 0], body_pos=[0, -2, 0], right_leg=[-14, 0, 10], left_leg=[14, 0, -10], lean=4, spin=0),
        0.18: W(right_arm=[-90, 40, 60], left_arm=[-40, 0, -50], torso=[0, 10, 0], head=[0, -6, 0], body_pos=[0, -2.4, 0], right_leg=[-20, 0, 14], left_leg=[20, 0, -14], lean=10, spin=200),
        0.30: W(right_arm=[-86, -62, 0], left_arm=[-80, -46, 0], torso=[2, -44, 0], head=[0, 34, 0], body_pos=[0, -2, 0], right_leg=[18, 0, 6], left_leg=[-22, 0, -6], lean=12, spin=360),
        0.46: W(right_arm=[-70, -40, 0], left_arm=[-66, -26, 0], torso=[2, -26, 0], head=[0, 20, 0], body_pos=[0, -1.2, 0], right_leg=[12, 0, 4], left_leg=[-14, 0, -4], lean=6, spin=360),
        0.66: W(spin=360)},
    "staff_c": {0.00: NBL,
        0.12: W(right_arm=[-172, 10, 10], left_arm=[-166, -10, -10], torso=[-10, 0, 0], head=[-20, 0, 0], body_pos=[0, 1.2, 0], right_leg=[4, 0, 6], left_leg=[-4, 0, -6], lean=-12),
        0.19: W(right_arm=[-42, -8, 0], left_arm=[-38, 8, 0], torso=[14, -4, 0], head=[22, 0, 0], body_pos=[0, -4, 0], right_leg=[-40, 0, 20], left_leg=[10, 0, -24], lean=30),
        0.42: W(right_arm=[-40, -8, 0], left_arm=[-36, 8, 0], torso=[12, -4, 0], head=[18, 0, 0], body_pos=[0, -3.6, 0], right_leg=[-36, 0, 18], left_leg=[10, 0, -22], lean=26),
        0.70: NBL},
})
# -- heavy (Dragon-Bone, Meimei's axe): wide cleave / ground-splitting overhead / rising uppercut. Slower, weightier.
ANIMS.update({
    "heavy_a": {0.00: NBL,
        0.14: W(right_arm=[-70, 80, 0], left_arm=[-62, 58, 0], torso=[-4, 62, 0], head=[0, -48, 0], body_pos=[0, -1.8, 0], right_leg=[-22, 0, 12], left_leg=[20, 0, -12], lean=-8),
        0.22: W(right_arm=[-86, -50, 0], left_arm=[-82, -32, 0], torso=[4, -40, 0], head=[0, 32, 0], body_pos=[0, -2.6, 0], right_leg=[22, 0, 6], left_leg=[-28, 0, -6], lean=14),
        0.30: W(right_arm=[-78, -80, -14], left_arm=[-72, -62, -10], torso=[6, -60, 0], head=[0, 44, 0], body_pos=[0, -2.8, 0], right_leg=[24, 0, 6], left_leg=[-30, 0, -6], lean=16),
        0.50: W(right_arm=[-66, -60, -8], left_arm=[-60, -44, -6], torso=[4, -46, 0], head=[0, 34, 0], body_pos=[0, -2.2, 0], right_leg=[20, 0, 4], left_leg=[-24, 0, -4], lean=12),
        0.78: NBL},
    "heavy_b": {0.00: NBL,
        0.18: W(right_arm=[-178, 12, 6], left_arm=[-172, -12, -6], torso=[-14, 4, 0], head=[-24, 0, 0], body_pos=[0, 1.4, 0], right_leg=[10, 0, 4], left_leg=[-10, 0, -4], lean=-16),
        0.25: W(right_arm=[-36, -8, 0], left_arm=[-32, 8, 0], torso=[16, -4, 0], head=[24, 0, 0], body_pos=[0, -5, 0], right_leg=[-46, 0, 22], left_leg=[14, 0, -26], lean=36),
        0.32: W(right_arm=[-24, -8, 0], left_arm=[-22, 8, 0], torso=[18, -4, 0], head=[26, 0, 0], body_pos=[0, -5.4, 0], right_leg=[-48, 0, 22], left_leg=[14, 0, -26], lean=40),
        0.60: W(right_arm=[-30, -8, 0], left_arm=[-28, 8, 0], torso=[14, -4, 0], head=[20, 0, 0], body_pos=[0, -4.6, 0], right_leg=[-42, 0, 20], left_leg=[12, 0, -24], lean=32),
        0.92: NBL},
    "heavy_c": {0.00: NBL,
        0.12: W(right_arm=[-10, -30, 0], left_arm=[-6, -10, 0], torso=[10, -30, 0], head=[8, 24, 0], body_pos=[0, -3.2, 0], right_leg=[-28, 0, 8], left_leg=[22, 0, -8], lean=18),
        0.20: W(right_arm=[-160, 30, 20], left_arm=[-150, 10, 10], torso=[-10, 26, 0], head=[-20, -18, 0], body_pos=[0, 0.8, 0], right_leg=[-6, 0, 0], left_leg=[6, 0, 0], lean=-12),
        0.28: W(right_arm=[-176, 40, 26], left_arm=[-168, 16, 14], torso=[-14, 32, 0], head=[-26, -22, 0], body_pos=[0, 1.4, 0], right_leg=[-4, 0, 0], left_leg=[4, 0, 0], lean=-16),
        0.48: W(right_arm=[-140, 24, 14], left_arm=[-130, 10, 8], torso=[-8, 18, 0], head=[-14, -12, 0], body_pos=[0, 0.4, 0], lean=-8),
        0.74: NBL},
})
# -- spear (Inverted Spear): lunging thrust / sweeping arc / twirl-and-stab
ANIMS.update({
    "spear_a": {0.00: NBL,
        0.07: W(right_arm=[-30, 30, 10], left_arm=[-70, 30, 0], torso=[0, 34, 0], head=[0, -28, 0], body_pos=[0, -0.8, 0], right_leg=[12, 0, 0], left_leg=[-8, 0, 0], lean=-6),
        0.13: W(right_arm=[-94, -6, 0], left_arm=[-88, 22, 0], torso=[6, -24, 0], head=[2, 18, 0], body_pos=[0, -2.6, 0], right_leg=[30, 0, 0], left_leg=[-38, 0, 0], lean=20),
        0.19: W(right_arm=[-98, -8, 0], left_arm=[-92, 24, 0], torso=[8, -28, 0], head=[4, 20, 0], body_pos=[0, -2.9, 0], right_leg=[32, 0, 0], left_leg=[-40, 0, 0], lean=24),
        0.34: W(right_arm=[-80, -4, 0], left_arm=[-70, 18, 0], torso=[4, -14, 0], head=[0, 10, 0], body_pos=[0, -1.6, 0], right_leg=[18, 0, 0], left_leg=[-22, 0, 0], lean=10),
        0.52: NBL},
    "spear_b": timescale(ANIMS["staff_a"], 0.92),
    "spear_c": {0.00: NBL,
        0.06: W(right_arm=[-90, 30, 50], left_arm=[-30, 0, -40], torso=[0, 20, 0], head=[0, -10, 0], body_pos=[0, -1, 0], lean=0, spin=0),
        0.20: W(right_arm=[-90, -30, 60], left_arm=[-30, 0, -50], torso=[0, -10, 0], head=[0, 6, 0], body_pos=[0, -1.4, 0], right_leg=[-14, 0, 10], left_leg=[14, 0, -10], lean=4, spin=300),
        0.27: W(right_arm=[-96, -6, 0], left_arm=[-90, 22, 0], torso=[6, -26, 0], head=[2, 20, 0], body_pos=[0, -2.8, 0], right_leg=[30, 0, 0], left_leg=[-38, 0, 0], lean=22, spin=360),
        0.44: W(right_arm=[-84, -4, 0], left_arm=[-76, 18, 0], torso=[4, -16, 0], head=[0, 12, 0], body_pos=[0, -1.8, 0], right_leg=[18, 0, 0], left_leg=[-22, 0, 0], lean=10, spin=360),
        0.62: W(spin=360)},
})
# -- hammer (Nobara): overhead hammer blow / side swing / rope lash (Black Rope melee)
ANIMS.update({
    "hammer_a": {0.00: NBL,
        0.08: W(right_arm=[-174, 6, 12], left_arm=[-60, 0, -20], torso=[-6, 14, 0], head=[-12, -6, 0], body_pos=[0, 0.5, 0], right_leg=[6, 0, 0], left_leg=[-6, 0, 0], lean=-8),
        0.14: W(right_arm=[-50, -4, 0], left_arm=[-10, 0, -20], torso=[8, -10, 0], head=[12, 6, 0], body_pos=[0, -2.2, 0], right_leg=[20, 0, 0], left_leg=[-24, 0, 0], lean=18),
        0.20: W(right_arm=[-36, -6, 0], left_arm=[0, 0, -22], torso=[10, -12, 0], head=[14, 8, 0], body_pos=[0, -2.6, 0], right_leg=[22, 0, 0], left_leg=[-26, 0, 0], lean=20),
        0.36: W(right_arm=[-56, -4, 0], left_arm=[-12, 0, -16], torso=[4, -6, 0], head=[6, 4, 0], body_pos=[0, -1.2, 0], right_leg=[12, 0, 0], left_leg=[-14, 0, 0], lean=8),
        0.54: NBL},
    "hammer_b": timescale(ANIMS["blade_b"], 0.95),
    "rope_a": timescale(ANIMS["blade_a"], 0.9),
})

# -- the tool abilities, with more life in them
ANIMS.update({
    # Chain: wind the arm round overhead twice, hurl, then haul it in hand over hand while the reel runs
    "chain_throw": {0.00: NBL,
        0.04: W(right_arm=[-160, 40, 30], left_arm=[-20, 0, -14], torso=[0, 20, 0], head=[0, -14, 0], body_pos=[0, -0.4, 0], lean=-4),
        0.08: W(right_arm=[-170, -30, 10], left_arm=[-20, 0, -14], torso=[0, 28, 0], head=[0, -20, 0], body_pos=[0, -0.6, 0], lean=-6),
        0.13: W(right_arm=[-76, -12, 0], left_arm=[20, 0, -18], torso=[4, -24, 0], head=[2, 18, 0], body_pos=[0, -1.6, 0], right_leg=[22, 0, 0], left_leg=[-26, 0, 0], lean=14),
        0.22: W(right_arm=[-84, -8, 0], left_arm=[-70, 20, 0], torso=[0, -10, 0], head=[0, 8, 0], body_pos=[0, -1.4, 0], right_leg=[18, 0, 0], left_leg=[-22, 0, 0], lean=6),
        0.32: W(right_arm=[-40, -4, 0], left_arm=[-86, 14, 0], torso=[-4, 12, 0], head=[-2, -6, 0], body_pos=[0, -1.8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0], lean=-8),
        0.42: W(right_arm=[-88, -6, 0], left_arm=[-36, 10, 0], torso=[-4, -12, 0], head=[-2, 8, 0], body_pos=[0, -1.8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0], lean=-8),
        0.52: W(right_arm=[-36, -4, 0], left_arm=[-86, 14, 0], torso=[-4, 12, 0], head=[-2, -6, 0], body_pos=[0, -1.8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0], lean=-8),
        0.62: W(right_arm=[-88, -6, 0], left_arm=[-34, 10, 0], torso=[-4, -12, 0], head=[-2, 8, 0], body_pos=[0, -1.8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0], lean=-8),
        0.74: W(right_arm=[-30, -4, 0], left_arm=[-26, 10, 0], torso=[-6, 0, 0], head=[-4, 0, 0], body_pos=[0, -1.2, 0], right_leg=[-8, 0, 0], left_leg=[6, 0, 0], lean=-10),
        0.95: NBL},
    "spear_thrust": ANIMS["spear_a"],
    "dagger_slash": ANIMS["dagger_a"],
    "hammer_strike": ANIMS["hammer_a"],
    "rope_lash": {0.00: NBL,
        0.05: W(right_arm=[-150, 30, 40], left_arm=[-20, 0, -12], torso=[0, 20, 0], head=[0, -12, 0], lean=-4),
        0.09: W(right_arm=[-176, -20, 20], left_arm=[-24, 0, -12], torso=[-4, 26, 0], head=[-6, -16, 0], body_pos=[0, 0.3, 0], lean=-8),
        0.15: W(right_arm=[-64, -24, 0], left_arm=[12, 0, -16], torso=[6, -26, 0], head=[6, 16, 0], body_pos=[0, -1.6, 0], right_leg=[-16, 0, 0], left_leg=[16, 0, 0], lean=14),
        0.22: W(right_arm=[-44, -40, -6], left_arm=[18, 0, -20], torso=[8, -32, 0], head=[8, 20, 0], body_pos=[0, -1.9, 0], right_leg=[-18, 0, 0], left_leg=[18, 0, 0], lean=16),
        0.36: W(right_arm=[-54, -24, 0], left_arm=[10, 0, -14], torso=[4, -18, 0], head=[4, 10, 0], body_pos=[0, -1, 0], lean=6),
        0.54: NBL},
    # Ratio: blade lifted overhead with a breath, a hard chop down onto the 7:3 line, the shoulders roll through it
    "ratio_chop": {0.00: NBL,
        0.08: W(right_arm=[-178, 12, 0], left_arm=[-172, -12, 0], torso=[-8, 10, 0], head=[-18, 0, 0], body_pos=[0, 0.8, 0], right_leg=[10, 0, 0], left_leg=[-10, 0, 0], lean=-10),
        0.15: W(right_arm=[-56, -12, 0], left_arm=[-50, 12, 0], torso=[8, -8, 0], head=[12, 0, 0], body_pos=[0, -2.8, 0], right_leg=[24, 0, 0], left_leg=[-30, 0, 0], lean=22),
        0.21: W(right_arm=[-36, -14, 0], left_arm=[-32, 14, 0], torso=[12, -10, 0], head=[16, 0, 0], body_pos=[0, -3.2, 0], right_leg=[26, 0, 0], left_leg=[-32, 0, 0], lean=26),
        0.48: W(right_arm=[-44, -12, 0], left_arm=[-40, 12, 0], torso=[8, -8, 0], head=[10, 0, 0], body_pos=[0, -2.6, 0], right_leg=[22, 0, 0], left_leg=[-28, 0, 0], lean=18),
        0.75: NBL},
    # Quick Draw cut: the draw explodes forward into a long lunge, the blade carried past the target, then a slow flourish
    "quickdraw_cut": {0.00: STANCE,
        0.04: W(**{"body_pos": [0, -3.4, 0], "right_arm": [-90, -40, 0], "left_arm": [-14, 22, -10], "torso": [0, -6, 0], "head": [0, 8, 0], "right_leg": [-36, 0, 0], "left_leg": [30, 0, 0], "lean": 22}),
        0.09: W(**{"body_pos": [0, -3.6, 0], "right_arm": [-96, -84, 0], "left_arm": [-8, 18, -12], "torso": [0, -38, 0], "head": [0, 26, 0], "right_leg": [-46, 0, 0], "left_leg": [40, 0, 0], "lean": 28}),
        0.40: W(**{"body_pos": [0, -3.2, 0], "right_arm": [-92, -80, 0], "left_arm": [-10, 20, -10], "torso": [0, -34, 0], "head": [0, 22, 0], "right_leg": [-42, 0, 0], "left_leg": [36, 0, 0], "lean": 22}),
        0.56: W(**{"body_pos": [0, -1.4, 0], "right_arm": [-60, 40, 30], "left_arm": [-30, 10, -10], "torso": [0, 10, 0], "head": [0, -6, 0], "right_leg": [-16, 0, 0], "left_leg": [14, 0, 0], "lean": 6}),
        0.80: NBL},
    # Dragon-Bone release: heave it up overhead and bring the stored force down into the ground
    "dragon_release": ANIMS["heavy_b"],
    "katana_release": {0.00: HASSO,
        0.05: W(**{"body_pos": [0, -2.2, 0], "right_arm": [-70, -30, 0], "left_arm": [-64, 10, 0], "torso": [0, -24, 0], "head": [0, 18, 0], "right_leg": [-30, 0, 0], "left_leg": [28, 0, 0], "lean": 18}),
        0.10: W(**{"body_pos": [0, -2.6, 0], "right_arm": [-48, -58, -10], "left_arm": [-44, -20, 0], "torso": [0, -42, 0], "head": [0, 30, 0], "right_leg": [-34, 0, 0], "left_leg": [32, 0, 0], "lean": 22}),
        0.40: W(**{"body_pos": [0, -2.2, 0], "right_arm": [-52, -54, -8], "left_arm": [-46, -16, 0], "torso": [0, -38, 0], "head": [0, 26, 0], "right_leg": [-30, 0, 0], "left_leg": [28, 0, 0], "lean": 18}),
        0.66: NBL},
    "staff_discharge": ANIMS["staff_c"],
    "axe_spin": {0.00: W(**{"right_arm": [-60, 70, 0], "left_arm": [-55, 50, 0], "torso": [0, 55, 0], "head": [0, -45, 0], "body_pos": [0, -2, 0], "right_leg": [-20, 0, 10], "left_leg": [20, 0, -10], "lean": -6, "spin": 0}),
        0.06: W(**{"right_arm": [-88, -64, 0], "left_arm": [-82, -44, 0], "torso": [0, -50, 0], "head": [0, 40, 0], "body_pos": [0, -2.4, 0], "right_leg": [-20, 0, 10], "left_leg": [20, 0, -10], "lean": 10, "spin": 90}),
        0.40: W(**{"right_arm": [-92, -70, 0], "left_arm": [-86, -50, 0], "torso": [0, -54, 0], "head": [0, 42, 0], "body_pos": [0, -2.6, 0], "right_leg": [-22, 0, 12], "left_leg": [22, 0, -12], "lean": 12, "spin": 720}),
        0.56: W(**{"right_arm": [-80, -60, -10], "left_arm": [-74, -40, -6], "torso": [4, -40, 0], "head": [0, 30, 0], "body_pos": [0, -2, 0], "right_leg": [18, 0, 6], "left_leg": [-22, 0, -6], "lean": 10, "spin": 720}),
        0.84: W(spin=720)},
    "nail_throw": {0.00: NBL,
        0.05: W(right_arm=[-130, 40, 10], left_arm=[-50, -10, -10], torso=[-2, 22, 0], head=[0, -16, 0], body_pos=[0, -0.4, 0], lean=-6),
        0.11: W(right_arm=[-80, -24, 0], left_arm=[10, 0, -14], torso=[4, -20, 0], head=[2, 14, 0], body_pos=[0, -1.2, 0], right_leg=[14, 0, 0], left_leg=[-16, 0, 0], lean=12),
        0.17: W(right_arm=[-60, -36, -4], left_arm=[16, 0, -18], torso=[6, -26, 0], head=[4, 18, 0], body_pos=[0, -1.4, 0], right_leg=[16, 0, 0], left_leg=[-18, 0, 0], lean=14),
        0.30: W(right_arm=[-70, -20, 0], left_arm=[6, 0, -12], torso=[2, -12, 0], head=[0, 8, 0], body_pos=[0, -0.6, 0], lean=6),
        0.46: NBL},
    "cloud_spin": {0.00: NBL,
        0.06: W(right_arm=[-82, 0, 72], left_arm=[-20, 0, -40], torso=[0, 10, 0], body_pos=[0, -2, 0], right_leg=[-20, 0, 14], left_leg=[20, 0, -14], lean=12, spin=0),
        0.40: W(right_arm=[-90, 0, 80], left_arm=[-24, 0, -46], torso=[0, 6, 0], body_pos=[0, -2.4, 0], right_leg=[-22, 0, 16], left_leg=[22, 0, -16], lean=14, spin=620),
        0.75: W(right_arm=[-80, 0, 70], left_arm=[-20, 0, -40], body_pos=[0, -2, 0], right_leg=[-20, 0, 14], left_leg=[20, 0, -14], lean=10, spin=1080),
        0.92: W(spin=1080)},
})

ROT_BONES = ("right_arm", "left_arm", "torso", "head", "right_leg", "left_leg")
_rot = lambda frame, bone: frame.get(bone, N)

def overshoot(name, amount=0.22):
    """Insert a follow-through frame just after the strike, carried past it by `amount` of the strike's own travel."""
    frames = ANIMS[name]
    ts = sorted(frames)
    best, bi = 0, -1
    for i in range(1, len(ts)):
        dt = max(0.01, ts[i] - ts[i - 1])
        sp = max(abs(x - y) for b in ROT_BONES for x, y in zip(_rot(frames[ts[i - 1]], b), _rot(frames[ts[i]], b))) / dt
        if sp > best: best, bi = sp, i
    if bi < 1 or bi >= len(ts) - 1 or ts[bi + 1] - ts[bi] < 0.12: return
    a, b = frames[ts[bi - 1]], frames[ts[bi]]
    o = dict(b)
    for bone in ROT_BONES:
        o[bone] = [y + (y - x) * amount for x, y in zip(_rot(a, bone), _rot(b, bone))]
    o["body.pos"] = [y + (y - x) * amount for x, y in zip(a.get("body.pos", N), b.get("body.pos", N))]
    frames[round(ts[bi] + min(0.06, (ts[bi + 1] - ts[bi]) / 2), 3)] = o

for _n in ("kamutoke_call", "crow_call", "dragon_parry", "doll_finisher", "doll_strike_a", "doll_strike_b", "rope_unravel", "crushing_blow", "leap_slam"):
    overshoot(_n)

# CAST_ANIM ids of the melee combos (appended after the existing BY_INDEX list) - kept in step with AnimIds.MELEE
MELEE = ["blade_a", "blade_b", "blade_c", "dagger_a", "dagger_b", "dagger_c", "staff_a", "staff_b", "staff_c",
         "heavy_a", "heavy_b", "heavy_c", "spear_a", "spear_b", "spear_c", "hammer_a", "hammer_b", "rope_a"]


# ---- hit reactions (played on their own layer, under any cast, so a cast always wins)
ANIMS.update({
    "flinch_light": {0.00: NB,
        0.05: F(torso=[-8, 10, 0], head=[-16, -8, 0], right_arm=[-24, 0, 16], left_arm=[-18, 0, -20], body_pos=[0, -0.4, 0], right_leg=[6, 0, 0], left_leg=[-4, 0, 0]),
        0.15: F(torso=[3, -3, 0], head=[5, 3, 0], right_arm=[-6, 0, 6], left_arm=[-6, 0, -6]),
        0.35: NB},
    "flinch_heavy": {0.00: NB,
        0.05: F(torso=[-16, 18, 0], head=[-26, -14, 0], right_arm=[-70, -30, 30], left_arm=[-60, 30, -30], body_pos=[0, -1.6, 0], right_leg=[18, 0, 6], left_leg=[-10, 0, -6]),
        0.18: F(torso=[-10, 10, 0], head=[-12, -6, 0], right_arm=[-50, -20, 20], left_arm=[-45, 20, -20], body_pos=[0, -2.2, 0], right_leg=[22, 0, 6], left_leg=[-24, 0, -6]),
        0.32: F(torso=[6, -4, 0], head=[8, 4, 0], right_arm=[-20, 0, 10], left_arm=[-16, 0, -10], body_pos=[0, -1.0, 0], right_leg=[8, 0, 0], left_leg=[-10, 0, 0]),
        0.60: NB},
})

# ---- Divergent Fist: draw the fist back as the energy gathers, then the strike (and Black Flash, a full-body drive)
ANIMS.update({
    "fist_charge": {0.00: NBL,
        0.15: W(right_arm=[30, 10, 18], left_arm=[-55, 20, -10], torso=[0, 28, 0], head=[0, -24, 0], body_pos=[0, -1.2, 0], right_leg=[12, 0, 6], left_leg=[-14, 0, -6], lean=-4),
        0.50: W(right_arm=[34, 10, 20], left_arm=[-58, 22, -10], torso=[0, 30, 0], head=[0, -26, 0], body_pos=[0, -1.4, 0], right_leg=[12, 0, 6], left_leg=[-14, 0, -6], lean=-4),
        0.75: NBL},
    "fist_strike": {0.00: NBL,
        0.04: W(right_arm=[20, 10, 14], torso=[0, 26, 0], head=[0, -22, 0], left_arm=[-50, 20, -10], body_pos=[0, -1, 0], lean=-4),
        0.10: W(right_arm=[-94, -6, 0], torso=[4, -30, 0], head=[2, 24, 0], left_arm=[24, 0, -16], body_pos=[0, -1.8, 0], right_leg=[22, 0, 0], left_leg=[-26, 0, 0], lean=14),
        0.16: W(right_arm=[-98, -8, 0], torso=[6, -36, 0], head=[3, 28, 0], left_arm=[30, 0, -18], body_pos=[0, -2.1, 0], right_leg=[24, 0, 0], left_leg=[-28, 0, 0], lean=17),
        0.30: W(right_arm=[-80, -6, 0], torso=[2, -20, 0], head=[0, 14, 0], left_arm=[14, 0, -12], body_pos=[0, -1.2, 0], right_leg=[14, 0, 0], left_leg=[-16, 0, 0], lean=8),
        0.48: NBL},
    "black_flash": {0.00: NBL,
        0.05: W(right_arm=[34, 14, 20], torso=[-4, 40, 0], head=[0, -32, 0], left_arm=[-70, 30, -14], body_pos=[0, -2, 0], right_leg=[16, 0, 8], left_leg=[-20, 0, -8], lean=-8),
        0.11: W(right_arm=[-98, -10, 0], torso=[8, -44, 0], head=[4, 34, 0], left_arm=[40, 0, -24], body_pos=[0, -3, 0], right_leg=[30, 0, 0], left_leg=[-38, 0, 0], lean=24),
        0.40: W(right_arm=[-96, -10, 0], torso=[8, -42, 0], head=[4, 32, 0], left_arm=[38, 0, -22], body_pos=[0, -3, 0], right_leg=[30, 0, 0], left_leg=[-38, 0, 0], lean=22),
        0.70: NBL},
})
# ---------------------------------------------------------------- polish pass
# Every animation gets, automatically:
#  - elbow bends: bent on the wind-up before the fastest move, snapped straight on the strike, relaxed otherwise;
#  - knee bends whenever the body is lowered (crouches, landings, braces), so the feet stay planted instead of sinking;
#  - easing: the fastest move snaps in with a slight overshoot, other quick moves ease out, the return to rest eases in and out.
# A frame can override with "<bone>.bend": degrees, or "_ease": an easing name.
ARMS, LEGS = ("right_arm", "left_arm"), ("right_leg", "left_leg")
ROT_BONES = ("right_arm", "left_arm", "torso", "head", "right_leg", "left_leg")
BEND_SIGN = {"right_arm": -1, "left_arm": -1, "right_leg": -1, "left_leg": -1}


def _rot(frame, bone):
    return frame.get(bone, N)


def _neutral(frame):
    return all(abs(v) < 0.5 for b in ROT_BONES for v in _rot(frame, b)) and all(abs(v) < 0.05 for v in frame.get("body.pos", N))



# Domain Expansion: the hand sign. Both hands drawn up together in front of the face, elbows out, feet planted wide,
# head bowed over the sign while the power gathers; a slow tightening through the hold.
ANIMS["domain_sign"] = {0.00: NB,
    0.25: F(right_arm=[-112, -34, -8], left_arm=[-100, 40, 10], head=[10, 0, 0], torso=[2, 0, 0], right_leg=[0, 0, 9], left_leg=[0, 0, -9], body_pos=[0, -0.6, 0]),
    1.20: F(right_arm=[-115, -36, -10], left_arm=[-103, 42, 12], head=[14, 0, 0], torso=[4, 0, 0], right_leg=[0, 0, 10], left_leg=[0, 0, -10], body_pos=[0, -0.9, 0]),
    1.95: F(right_arm=[-118, -38, -10], left_arm=[-106, 44, 12], head=[16, 0, 0], torso=[5, 0, 0], right_leg=[0, 0, 11], left_leg=[0, 0, -11], body_pos=[0, -1.1, 0]),
    2.40: NB}
# Domain Expansion: it opens. The sign thrown apart, arms flung wide, chest and face up as the barrier closes.
ANIMS["domain_open"] = {0.00: F(right_arm=[-118, -38, -10], left_arm=[-106, 44, 12], head=[16, 0, 0], torso=[5, 0, 0], body_pos=[0, -1.1, 0]),
    0.12: F(right_arm=[-60, -10, 85], left_arm=[-60, 10, -85], head=[-20, 0, 0], torso=[-10, 0, 0], right_leg=[0, 0, 8], left_leg=[0, 0, -8], body_pos=[0, 0.4, 0]),
    0.90: F(right_arm=[-55, -10, 80], left_arm=[-55, 10, -80], head=[-16, 0, 0], torso=[-8, 0, 0], right_leg=[0, 0, 8], left_leg=[0, 0, -8], body_pos=[0, 0.2, 0]),
    1.40: NB}
# Simple Domain: sink low, weight forward, the left hand out low over the circle and the right held back at the hip -
# ready to cut whatever crosses the line. Held as long as the domain is up.
ANIMS["simple_domain"] = {0.00: NB,
    0.30: F(right_arm=[22, 0, 14], left_arm=[-48, 22, -6], torso=[16, 8, 0], head=[-12, -8, 0], right_leg=[-10, 0, 6], left_leg=[-24, 0, -6], body_pos=[0, -3.2, 0]),
    1.50: F(right_arm=[24, 0, 15], left_arm=[-50, 24, -6], torso=[17, 8, 0], head=[-13, -8, 0], right_leg=[-10, 0, 6], left_leg=[-24, 0, -6], body_pos=[0, -3.3, 0]),
    60.0: F(right_arm=[24, 0, 15], left_arm=[-50, 24, -6], torso=[17, 8, 0], head=[-13, -8, 0], right_leg=[-10, 0, 6], left_leg=[-24, 0, -6], body_pos=[0, -3.3, 0])}

# Reverse Cursed Technique: calm and still - the right hand laid flat over the heart, the left loose at the side,
# head bowed, weight settled. Held as long as it's channelled.
_rct = F(right_arm=[-62, 38, 6], left_arm=[8, 0, -10], head=[14, 0, 0], torso=[4, 0, 0], body_pos=[0, -0.4, 0])
ANIMS["rct_self"] = {0.00: NB, 0.35: _rct, 1.2: F(right_arm=[-64, 39, 6], left_arm=[9, 0, -11], head=[15, 0, 0], torso=[5, 0, 0], body_pos=[0, -0.5, 0]), 60.0: _rct}
# ...put out into someone: the right palm held open toward them, the left hand still over the heart.
_out = F(right_arm=[-84, -4, 0], left_arm=[-58, -36, -4], head=[4, 0, 0], torso=[-2, -6, 0], right_leg=[-8, 0, 0], left_leg=[8, 0, 0])
ANIMS["rct_out"] = {0.00: NB, 0.25: _out, 1.2: F(right_arm=[-86, -4, 0], left_arm=[-60, -37, -4], head=[5, 0, 0], torso=[-2, -6, 0], right_leg=[-8, 0, 0], left_leg=[8, 0, 0]), 60.0: _out}

# Hakari: a short hooked punch with rough energy, both hands thrown wide to call the shutters, a sidearm sling of
# steel balls, and both fists up for the jackpot.
ANIMS["rough_punch"] = {0.00: NB,
                        0.08: F(right_arm=[-60, 30, 10], torso=[0, 24, 0], head=[0, -8, 0], right_leg=[-10, 0, 0], left_leg=[10, 0, 0]),
                        0.16: F(right_arm=[-92, -12, 0], torso=[4, -22, 0], head=[2, 10, 0], right_leg=[-14, 0, 0], left_leg=[12, 0, 0], body_pos=[0, -0.2, 0]),
                        0.45: NB}
ANIMS["shutter_call"] = {0.00: NB,
                         0.12: F(right_arm=[-90, -70, 0], left_arm=[-90, 70, 0], torso=[-4, 0, 0], head=[-6, 0, 0]),
                         0.26: F(right_arm=[-88, 4, 0], left_arm=[-88, -4, 0], torso=[6, 0, 0], head=[4, 0, 0], body_pos=[0, -0.3, 0]),
                         0.70: NB}
ANIMS["ball_rush"] = {0.00: NB,
                      0.10: F(right_arm=[-30, 60, 40], torso=[0, 30, 0], head=[0, -10, 0]),
                      0.22: F(right_arm=[-95, -30, -10], torso=[2, -25, 0], head=[0, 8, 0], right_leg=[-10, 0, 0], left_leg=[8, 0, 0]),
                      0.60: NB}
ANIMS["jackpot"] = {0.00: NB,
                    0.15: F(right_arm=[-170, 0, -20], left_arm=[-170, 0, 20], head=[-25, 0, 0], torso=[-6, 0, 0]),
                    0.55: F(right_arm=[-165, 0, -26], left_arm=[-165, 0, 26], head=[-28, 0, 0], torso=[-8, 0, 0], body_pos=[0, 0.1, 0]),
                    1.20: NB}


def polish(name, frames):
    ts = sorted(frames)
    speed = [0.0] * len(ts)
    for i in range(1, len(ts)):
        dt = max(0.01, ts[i] - ts[i - 1])
        a, b = frames[ts[i - 1]], frames[ts[i]]
        speed[i] = max(abs(x - y) for bone in ROT_BONES for x, y in zip(_rot(a, bone), _rot(b, bone))) / dt
    top = max(speed) if speed else 0
    strike = speed.index(top) if top > 350 else -1
    bends, ease, crouch = {}, {}, {}
    for i, t in enumerate(ts):
        f = frames[t]
        bd = {}
        if _neutral(f):
            for bone in ARMS + LEGS:
                bd[bone] = 0
        else:
            for arm in ARMS:
                posed = max(abs(v) for v in _rot(f, arm)) > 15
                if i == strike:
                    bd[arm] = 0                              # full extension on the hit
                elif i == strike - 1:
                    bd[arm] = 38 if posed else 12            # cocked back for it
                else:
                    bd[arm] = 16 if posed else 6
            drop = -f.get("body.pos", N)[1]
            for leg in LEGS:
                if drop > 0.3:
                    # a real crouch (legs are 12px: 6 thigh, 6 shin): swing the thigh forward by th and fold the knee 2*th,
                    # which lowers the hip by exactly the body's drop and keeps the foot under it on the ground
                    th = math.degrees(math.acos(max(0.0, 1 - min(drop, 10) / 12)))
                    r = list(_rot(f, leg))
                    r[0] = r[0] * 0.4 - th
                    crouch.setdefault(t, {})[leg] = r
                    bd[leg] = min(150.0, 2 * th)
                else:
                    bd[leg] = max(0.0, -_rot(f, leg)[0] - 15) * 0.6   # a leg swung forward bends a little at the knee
        for bone in ARMS + LEGS:
            if bone + ".bend" in f:
                bd[bone] = f[bone + ".bend"]
        bends[t] = bd
        if "_ease" in f:
            ease[t] = f["_ease"]
        elif i == 0:
            ease[t] = None
        elif i == strike:
            ease[t] = "easeoutback"
        elif _neutral(f) and i == len(ts) - 1:
            ease[t] = "easeinoutsine"
        elif speed[i] > 220:
            ease[t] = "easeoutcubic"
        else:
            ease[t] = None
    return bends, ease, crouch


def key(v, easing):
    k = {"post": v}
    if easing:
        k["easing"] = easing
    else:
        k["lerp_mode"] = "catmullrom"
    return k


out = sys.argv[1]
for name, frames in ANIMS.items():
    bones = {}
    bends, ease, crouch = polish(name, frames)
    for t, frame in sorted(frames.items()):
        frame = dict(frame, **crouch.get(t, {}))
        for bone, rot in frame.items():
            if bone.startswith("_") or bone.endswith(".bend"):
                continue
            name_, ch = (bone.split(".")[0], "position") if bone.endswith(".pos") else (bone, "rotation")
            bones.setdefault(name_, {}).setdefault(ch, {})[f"{t:.2f}"] = key(rot, ease[t])
        for bone, deg in bends[t].items():
            bones.setdefault(bone, {}).setdefault("bend", {})[f"{t:.2f}"] = key([deg * BEND_SIGN[bone], 0, 0], ease[t])
    anim = {"animation_length": max(frames), "bones": bones}
    if name in HOLD:
        anim["loop"] = "hold_on_last_frame"
    doc = {"format_version": "1.8.0", "animations": {name: anim}}
    with open(os.path.join(out, name + ".json"), "w") as f:
        json.dump(doc, f, indent=2)
    print(name, "length", max(frames), "bones", ", ".join(bones))


# ---- whole-body lean/spin curves for PlayerLean (from "_lean"/"_spin" frame keys)
java = ["package com.jacob.jjk.client.anim;", "", "import java.util.HashMap;", "import java.util.Map;", "",
        "/** Generated by make_anims.py: whole-body lean and spin curves, by animation name. Do not edit. */",
        "final class LeanData {", "    /** name -> {times, degrees}. */",
        "    static final Map<String, float[][]> LEAN = new HashMap<>(), SPIN = new HashMap<>();", "    static {"]
for name, frames in sorted(ANIMS.items()):
    for key, table in (("_lean", "LEAN"), ("_spin", "SPIN")):
        if not any(key in f for f in frames.values()):
            continue
        ts = sorted(frames)
        last = 0.0
        vals = []
        for t in ts:
            v = frames[t].get(key)
            if v is None:
                v = last if key == "_spin" else 0.0
            last = v
            vals.append(v)
        java.append(f'        {table}.put("{name}", new float[][]{{{{{", ".join(f"{t:.3f}f" for t in ts)}}}, {{{", ".join(f"{v:.1f}f" for v in vals)}}}}});')
java += ["    }", "", "    private LeanData() {}", "}", ""]
with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "src/main/java/com/jacob/jjk/client/anim/LeanData.java"), "w") as f:
    f.write("\n".join(java))
print("LeanData.java written")
