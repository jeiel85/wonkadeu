"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: cards slapped on wood, a bomb's fuse, ice, a megaphone, and a cheap trot band of the seventies (organ, twanging guitar, electric bass, rhythm box) are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def bell(f, s=1.0, hard=.6): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-3.6 * x) + hard * .45 * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-8 * x) + hard * .3 * np.sin(2 * np.pi * f * 5.4 * x) * np.exp(-19 * x)) * np.minimum(1, x / .001) * np.minimum(1, (s - x) / .02).clip(0, 1)
def smack(hard=1.0, deep=1.0):
    """A card slapped flat on a wooden table: the crack of the card, the air under it, the wood."""
    s = .24; return mix((0, high(noise(.02), 2600) * decay(.02, 190, .0002), 1.1 * hard), (0, band(noise(.07), 700, 3600) * decay(.07, 60, .0004), .9), (.001, boom(210 * deep, 84 * deep, s, 24), .9), (.004, bar(330 * deep, .12, 34), .35))
def paper(s=.09, k=30): return band(noise(s), 1600, 6800) * decay(s, k, .006)
def organ(f, s, soft=1.0, sway=6.2):
    """A cheap electric organ: drawbars, a key click, a sway that comes late."""
    x = t(s); v = 1 + .007 * np.minimum(1, np.maximum(0, x - .12) / .15) * np.sin(2 * np.pi * sway * x); p = 2 * np.pi * np.cumsum(f * v) / R; y = sum(a * np.sin(k * p) for k, a in ((.5, .28), (1, 1), (2, .62), (3, .42), (4, .26), (6, .16 * soft), (8, .12 * soft))); return (np.tanh(y * .8) + high(noise(s), 3000) * np.exp(-300 * x) * .25) * np.minimum(1, x / .006) * np.minimum(1, (s - x) / .025).clip(0, 1)
def lick(notes, s):
    """One breath of the lead organ over several notes that slide into each other: (from second, note)."""
    x = t(s); f = np.full(len(x), float(hz(notes[0][1])));
    for a, n in notes[1:]: i = int(a * R); g = min(len(x) - i, int(.03 * R)); f[i:] = hz(n); f[i:i + g] = np.geomspace(f[max(0, i - 1)], hz(n), g)
    late = np.maximum(0, x - notes[-1][0] - .10); p = 2 * np.pi * np.cumsum(f * (1 + .011 * np.minimum(1, late / .12) * np.sin(2 * np.pi * 6.4 * x))) / R; y = np.sin(p) + .6 * np.sin(2 * p + .3) + .5 * np.sin(3 * p) + .3 * np.sin(5 * p) + .22 * np.sin(7 * p); return np.tanh(y * .9) * np.minimum(1, x / .008) * np.minimum(1, (s - x) / .03).clip(0, 1)
def twang(f, s=.22): x = t(s); return sum(np.sin(2 * np.pi * f * k * x * (1 + .0002 * k * k)) * np.exp(-(9 + 5 * k) * x) / k ** .7 for k in range(1, 9)) * np.minimum(1, x / .001) * np.minimum(1, (s - x) / .01).clip(0, 1)
def bass(f, s): x = t(s); return np.tanh(1.6 * (np.sin(2 * np.pi * f * x) + .5 * np.sin(4 * np.pi * f * x) * np.exp(-9 * x) + .25 * np.sin(6 * np.pi * f * x) * np.exp(-16 * x))) * np.exp(-2.4 * x) * np.minimum(1, x / .004) * np.minimum(1, (s - x) / .03).clip(0, 1)
def snare(s=.12): return mix((0, high(noise(s), 1500) * decay(s, 36, .0006), .9), (0, boom(240, 180, .07, 44), .5))
def hat(s=.04, k=110): return high(noise(s), 7000) * decay(s, k, .0004)
def horn(f, s): x = t(s); p = 2 * np.pi * f * x; y = np.tanh(3 * (np.sin(p) + .6 * np.sin(2 * p + .5) + .5 * np.sin(3 * p))); return band(y, 500, 3400) * np.minimum(1, x / .01) * np.minimum(1, (s - x) / .03).clip(0, 1)

S = {}
S["slam"] = lambda: (smack(1.2, 1.0), .95)
S["slap"] = lambda: (smack(.8, .82), .75)
S["along"] = lambda: (smack(1.0, 1.25), .8)
S["wrong"] = lambda: (mix((0, horn(150, .11), .8), (.14, horn(132, .2), .9), (0, smack(.3, .6), .4)), .6)
S["card"] = lambda: (mix((0, paper(.07, 42), .8), (.03, smack(.5, 1.5), .45)), .5)
S["fuse"] = lambda: (mix((0, smack(1.2, .7), .8), (.02, high(noise(.5), 3400) * decay(.5, 5, .02), .4), (.02, np.sin(2 * np.pi * np.cumsum(520 + 900 * t(.3) / .3) / R) * decay(.3, 7, .01), .35)), .8)
S["rally"] = lambda: (mix((0, smack(1.4, .75), .9), (.0, np.sin(2 * np.pi * np.cumsum(620 + 1500 * t(.26) / .26) / R) * decay(.26, 6, .008), .5), (0, high(noise(.35), 3000) * decay(.35, 8, .01), .4), (.05, bell(1320, .4), .3)), .9)
S["burst"] = lambda: (room(mix((0, boom(170, 38, .6, 7), 1.2), (0, low(noise(.5), 1400) * decay(.5, 9, .002), .9), (.02, high(noise(.3), 2500) * decay(.3, 14, .002), .4)), .4, .15), 1.0)
S["stop"] = lambda: (mix((0, bar(880, .5, 8), .8), (0, bar(1330, .4, 11), .5), (0, smack(1.3, .7), .8)), .85)
S["ice"] = lambda: (room(mix(*[(k * .025, bell(2100 + 330 * (k * 5 % 7), .35, 1), .35) for k in range(8)], (0, grains(.35, 120, 2500, 9000, 6), .6)), .4, .25), .7)
S["wild"] = lambda: (room(mix(*[(k * .045, bell(hz(n), .7), .45) for k, n in enumerate((72, 76, 79, 84, 88))]), .4, .2), .65)
S["march"] = lambda: (mix(*[(k * .07, snare(.08), .5 + .1 * k) for k in range(4)]), .7)
S["sent"] = lambda: (mix((0, paper(.22, 9) * np.sin(np.pi * t(.22) / .22), .9), (.02, np.sin(2 * np.pi * np.cumsum(380 + 620 * t(.18) / .18) / R) * decay(.18, 12, .01), .35)), .55)
S["turned"] = lambda: (mix((0, paper(.12, 20), .8)), .45)
S["last"] = lambda: (mix((0, bell(1568, .5), .6), (.09, bell(1568, .5), .6), (.18, bell(2093, .8), .7), (0, boom(120, 60, .2, 18), .6)), .85)
S["shout"] = lambda: (room(mix((0, horn(392, .12), .6), (.13, horn(392, .1), .6), (.24, horn(523, .5), .8), (.24, horn(659, .5), .6), (.24, horn(784, .5), .5), (.24, snare(.2), .7), (.24, high(noise(.6), 5000) * decay(.6, 6, .002), .35)), .4, .15), .9)
S["late"] = lambda: (mix((0, horn(330, .16), .7), (.17, horn(262, .34), .8), (.17, boom(130, 60, .2, 16), .7)), .75)
S["trick"] = lambda: (mix(*[(k * .06, lick([(0, 76 + 3 * (k % 2)), (.02, 78 + 3 * (k % 2))], .055), .5) for k in range(5)]), .5)
S["nap"] = lambda: (mix((0, low(noise(.9), 700) * (.5 + .5 * np.sin(2 * np.pi * 26 * t(.9))) * np.sin(np.pi * t(.9) / .9) ** 1.4, 1), (.95, band(noise(.5), 900, 2600) * np.sin(np.pi * t(.5) / .5) ** 2, .25)), .5)
S["chop"] = lambda: (mix((0, bar(420, .12, 26), .9), (0, high(noise(.05), 1800) * decay(.05, 80, .0002), 1.1), (0, boom(260, 70, .25, 18), 1), (.01, grains(.25, 60, 900, 4200, 8), .7)), .95)
S["won"] = lambda: (room(mix(*[(a, organ(hz(n), d), .30) for a, d, ns in ((0, .12, (69, 72, 76)), (.14, .12, (69, 72, 76)), (.28, .12, (71, 74, 77)), (.42, .7, (72, 76, 81, 84))) for n in ns], (0, snare(), .6), (.14, snare(), .6), (.28, snare(), .6), (.42, snare(.2), .9), (.42, high(noise(1.0), 5000) * decay(1.0, 4, .002), .4), (.42, bass(hz(45), .6), .8)), .6, .2), .9)
S["lost"] = lambda: (room(mix(*[(a, lick([(0, n), (.10, n - 1)], d), .4) for a, n, d in ((0, 76, .28), (.30, 74, .28), (.60, 72, .28), (.90, 69, 1.0))], (.90, bass(hz(33), .9), .8)), .7, .25), .8)
S["over"] = lambda: (room(mix(*[(a, twang(hz(n), 1.2), .5) for a, n in ((0, 69), (.14, 72), (.28, 76), (.42, 81), (.70, 80), (.84, 81))], (.42, bass(hz(45), .8), .7)), .7, .22), .8)
S["part"] = lambda: (mix((0, smack(.8, 1.4), .6), (.08, bell(1175, .5), .5), (.15, bell(1760, .7), .6)), .7)
S["tick"] = lambda: (bar(1250, .06, 60), .5)
S["deal"] = lambda: (mix(*[(k * .055, mix((0, paper(.05, 50), .8), (.02, smack(.4, 1.6), .4)), .8) for k in range(8)]), .55)
S["button"] = lambda: (smack(.5, 1.7), .45)
S["coin"] = lambda: (mix((0, smack(.7, 1.9), .7), (.03, bell(2093, .4), .4)), .5)

def trot(slow):
    """Trot, as it came out of loudspeakers on the market: oom-pah of bass and guitar, a rhythm box, and an organ that bends every long note. The table: quick, in A minor, 32 bars. The alley: the same tune at half the pace, for one tired guitar and the organ far away."""
    global rng; rng = np.random.default_rng(5 if slow else 12); bpm = 86 if slow else 152; beat = 60 / bpm; bars = 16 if slow else 32; total = int(R * beat * 4 * bars); out = np.zeros(total + R * 4)
    def at(b, x, g): i = max(0, int((b + rng.normal(0, .004)) * beat * R)); out[i:i + len(x)] += x[:len(out) - i] * g
    chords = {"Am": (45, 40, (69, 72, 76)), "Dm": (38, 45, (69, 74, 77)), "E": (40, 47, (68, 71, 76)), "F": (41, 48, (69, 72, 77)), "G": (43, 38, (67, 71, 74)), "C": (48, 43, (67, 72, 76))}
    A = "Am Am Dm Am E E Am Am Am Am Dm Am E E Am Am".split(); B = "Dm Dm Am Am G G C C Dm Dm Am Am F E Am Am".split()
    # Two halves of sixteen bars: (beat, note, long).
    a = [(0, 76, 1), (1, 76, .5), (1.5, 77, .5), (2, 76, 1), (3, 72, 1), (4, 69, 3), (7, 71, 1), (8, 72, 1), (9, 74, .5), (9.5, 72, .5), (10, 71, 1), (11, 69, 1), (12, 76, 3.5), (16, 80, 1), (17, 80, .5), (17.5, 81, .5), (18, 80, 1), (19, 76, 1), (20, 74, 1.5), (21.5, 72, .5), (22, 71, 2), (24, 72, .5), (24.5, 71, .5), (25, 69, 1), (26, 68, 1), (27, 71, 1), (28, 69, 3)]
    a = a + [(b + 32, n, d) for b, n, d in a[:-2]] + [(59, 68, 1), (60, 69, .5), (60.5, 72, .5), (61, 76, .5), (61.5, 81, 1.5)]
    b_ = [(0, 81, 1.5), (1.5, 82, .25), (1.75, 81, .25), (2, 77, 1), (3, 74, 1), (4, 77, 1), (5, 76, .5), (5.5, 74, .5), (6, 77, 2), (8, 76, 1.5), (9.5, 77, .25), (9.75, 76, .25), (10, 72, 1), (11, 69, 1), (12, 76, 3), (16, 79, 1.5), (17.5, 81, .25), (17.75, 79, .25), (18, 74, 1), (19, 71, 1), (20, 74, 1), (21, 79, 1), (22, 77, 1), (23, 74, 1), (24, 76, 3.5), (32, 81, 1), (33, 81, .5), (33.5, 83, .5), (34, 81, 1), (35, 77, 1), (36, 74, 2), (38, 77, 1), (39, 81, 1), (40, 84, 1.5), (41.5, 83, .5), (42, 81, 1), (43, 76, 1), (44, 72, 3), (48, 77, 1), (49, 76, 1), (50, 74, 1), (51, 72, 1), (52, 71, 1), (53, 76, 1), (54, 80, 1), (55, 83, 1), (56, 81, 1.5), (57.5, 80, .25), (57.75, 81, .25), (58, 76, 1), (59, 72, 1), (60, 69, 2.5)]
    def sing(b, n, d, g, up=0):
        long = d * beat * .93; at(b, lick([(0, n + up - (2 if d >= 1 and n % 12 in (4, 9, 0) else 0)), (.045, n + up)] + ([(long * .62, n + up + 1), (long * .62 + .07, n + up)] if d >= 2 else []), long) if d >= 1 else lick([(0, n + up)], long), g)
    if slow:
        for b, c in enumerate(A): r, f, up = chords[c]; at(b * 4, twang(hz(r), 1.6), .42); at(b * 4 + 2, twang(hz(f), 1.4), .30); [at(b * 4 + k + .5 * j, twang(hz(n), .9), .13) for k in (1, 3) for j, n in enumerate(up[:2])]
        for b, n, d in a: at(b, low(lick([(0, n - 12)], d * beat * .95), 1500), .085)
        for b in range(0, 64, 8): at(b + 6.5, high(noise(1.6), 3800) * np.sin(np.pi * t(1.6) / 1.6) ** 2, .010)
    else:
        for b, c in enumerate(A + B):
            r, f, up = chords[c]; at(b * 4, bass(hz(r), beat * .95), .62); at(b * 4 + 2, bass(hz(f), beat * .95), .55); (at(b * 4 + 3.5, bass(hz(r + 2 if r < 43 else r - 2), beat * .4), .4) if b % 2 else None)
            for k in (1, 3): [at(b * 4 + k, twang(hz(n - 12), .16), .13) for n in up]; at(b * 4 + k, snare(), .26); at(b * 4 + k + .5, twang(hz(up[1]), .1), .07)
            at(b * 4, boom(130, 52, .2, 18), .6); at(b * 4 + 2, boom(130, 52, .18, 20), .5); [at(b * 4 + k * .5, hat(), .10 if k % 2 else .06) for k in range(8)]
            if b % 8 == 7: [at(b * 4 + 2 + k * .25, snare(.07), .10 + .035 * k) for k in range(8)]
        for b, n, d in a: sing(b, n, d, .20)
        for b, n, d in b_: sing(64 + b, n, d, .20)
        # The organ answers where the tune holds its breath.
        for b, ns in ((5, (76, 74, 72)), (13, (81, 80, 76)), (29, (72, 76, 81)), (37, (76, 74, 72)), (45, (81, 80, 76)), (77, (81, 79, 76)), (89, (84, 83, 79)), (109, (81, 79, 76))): [at(b + .5 + k * .5, organ(hz(n + 12), beat * .4), .055) for k, n in enumerate(ns)]
        for b, c in enumerate(B): [at(64 + b * 4, organ(hz(n - 12), beat * 3.9, .3), .030) for n in chords[c][2]]
    ir = low(noise(.5) * np.exp(-9 * t(.5)), 3600); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * (.24 if slow else .10); loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
S["alley"] = lambda: (trot(True), .6, True, 3)
S["duel"] = lambda: (trot(False), .6, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
