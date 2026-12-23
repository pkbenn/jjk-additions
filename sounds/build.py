"""
Render every sound in library.py to .ogg, write sounds.json and subtitle lang entries, and a QA report.

    python3 sounds/build.py            # all
    python3 sounds/build.py name ...   # only these
"""
import json, os, sys, time, zlib
import numpy as np
sys.path.insert(0, os.path.dirname(__file__))
import synth
from library import S

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "jjk")
OUT = os.path.join(ROOT, "sounds")
# Per-folder loudness targets (peak dBFS): UI cues sit under the action, big techniques get the full range.
PEAK = {"puppet": -1.0, "qte": -4.0, "curse": -2.0, "gojo": -1.0, "heavenly": -1.0, "tools": -1.5, "prison": -1.5, "shadows": -1.5, "speech": -1.0, "boogie": -1.0, "blood": -1.5, "spirit": -1.0, "transfig": -1.5, "projection": -1.5, "flames": -1.0, "ice": -1.5, "domain": -1.0, "rct": -1.5, "sites": -1.0, "gamble": -1.0, "polish": -1.5, "batch4": -1.5}
# Average-loudness ceilings (RMS dBFS): sustained sounds are pulled down so loops and drones never bury the hits.
RMS_CAP = {"blue_loop": -21.0, "purple_loop": -21.0, "katana_charge": -18.0, "fist_charge": -18.0, "eye_charge": -18.0,
           "crush_charge": -18.0, "reel_spin": -17.0, "curse_ambient": -22.0, "curse_reveal": -23.0, "heartbeat": -16.0, "prison_drone": -22.0, "prison_heartbeat": -18.0}
DEFAULT_RMS_CAP = -15.0

only = set(sys.argv[1:])
report = []
sounds_json = {}
subtitles = {}
renders = {}
for name, (folder, variants, subtitle, fn) in S.items():
    files = []
    for v in range(variants):
        fname = name if variants == 1 else f"{name}_{v + 1}"
        files.append(f"jjk:{folder}/{fname}")
        if only and name not in only:
            continue
        synth.seed(zlib.crc32(f"{name}:{v}".encode()))   # deterministic across runs
        t0 = time.time()
        x = synth.finish(fn(v), PEAK[folder])
        cap = RMS_CAP.get(name, DEFAULT_RMS_CAP)
        r = 20 * np.log10(np.sqrt(np.mean(x ** 2)) + 1e-9)
        if r > cap:
            x *= 10 ** ((cap - r) / 20)
        synth.write_ogg(os.path.join(OUT, folder, fname + ".ogg"), x)
        rms = 20 * np.log10(np.sqrt(np.mean(x ** 2)) + 1e-9)
        report.append(f"{folder}/{fname:24s} {len(x) / synth.SR:5.2f}s  rms {rms:6.1f} dB  ({time.time() - t0:.1f}s)")
        renders[f"{folder}/{fname}"] = x
    sounds_json[name] = {"subtitle": f"subtitles.jjk.{name}", "sounds": [{"name": f} for f in files]}
    subtitles[f"subtitles.jjk.{name}"] = subtitle

with open(os.path.join(ROOT, "sounds.json"), "w") as f:
    json.dump(sounds_json, f, indent=2)
lang_path = os.path.join(ROOT, "lang", "en_us.json")
lang = json.load(open(lang_path))
lang.update(subtitles)
json.dump(lang, open(lang_path, "w"), indent=2, ensure_ascii=False)
print("\n".join(report))
print(f"{len(S)} sound events, {sum(v[1] for v in S.values())} files")

# QA: spectrogram sheet of everything rendered this run
if renders and os.environ.get("SPECTRO"):
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    names = list(renders)
    cols = 6
    rows = (len(names) + cols - 1) // cols
    fig, axes = plt.subplots(rows, cols, figsize=(cols * 3.2, rows * 2.2))
    for ax, nm in zip(axes.flat, names):
        x = renders[nm]
        ax.specgram(x, NFFT=1024, Fs=synth.SR, noverlap=768, cmap="magma", vmin=-120)
        ax.plot(np.linspace(0, len(x) / synth.SR, 400), 9000 + 8000 * np.interp(np.linspace(0, len(x) - 1, 400), np.arange(len(x)), np.abs(x)), lw=0.6, color="cyan")
        ax.set_ylim(0, 18000)
        ax.set_title(nm, fontsize=7)
        ax.tick_params(labelsize=5)
    for ax in axes.flat[len(names):]:
        ax.axis("off")
    plt.tight_layout()
    plt.savefig(os.environ["SPECTRO"], dpi=70)
