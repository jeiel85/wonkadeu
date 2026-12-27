"""Prints everything that is not drawn by hand the way a cheap offset press would: the fronts of the 54 cards, the labels and boards of the buttons (nearly white, coloured in the game), and the name of the game.
Every colour is a plate of its own, a little out of register with the black one; shades are halftone dots; the ink has gaps and the card has fibres.
Court figures come from art/new/court.png (cut by tools/art.py into build/court-*.png); while they are missing a large letter stands in."""
from pathlib import Path
import sys
from multiprocessing import Pool
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, distance_transform_edt, gaussian_filter
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(3); np_noise = {}
CARD, BLACK, RED, BLUE, YELLOW, GREEN = [np.array(c, float) for c in ((244, 232, 201), (29, 26, 27), (224, 58, 30), (30, 79, 163), (246, 184, 26), (47, 120, 62))]
def font(size, name="title"): return ImageFont.truetype(str(ROOT / f"assets/fonts/{name}.ttf"), int(size))
def noise(h, w, s):
    """Grain so many pixels wide. (Made once for each size, then moved about: that is as good and much quicker.)"""
    k = (h, w, s)
    if k not in np_noise: a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); np_noise[k] = a / a.std()
    return np.roll(np_noise[k], (int(rng.integers(h)), int(rng.integers(w))), (0, 1))
def shift(m, dx, dy): return np.roll(np.roll(m, dy, 0), dx, 1)
def dots(h, w, step, part, turn=.4):
    """A halftone: `part` (0 to 1, may be a picture) of the paper is covered."""
    y, x = np.mgrid[0:h, 0:w]; c, s = np.cos(turn), np.sin(turn); u = (x * c + y * s) / step; v = (y * c - x * s) / step; d = np.hypot(u - np.round(u), v - np.round(v)); return np.clip((np.sqrt(np.clip(part, 0, 1) / np.pi) * 1.12 - d) * step * .9 + .5, 0, 1)
class Sheet:
    """A piece of card that plates are pressed on."""
    def __init__(self, w, h, ground=CARD): self.w, self.h = w, h; g = 1 + noise(h, w, .8) * .010 + noise(h, w, (.7, 5)) * .010 + noise(h, w, 40) * .012; self.px = ground[None, None] * g[..., None]
    def press(self, plate, ink, gaps=1.0):
        """One plate: `plate` is how much ink lies where (0 to 1). Ink lies over what is there like a glaze; black covers."""
        a = plate * np.clip(1.0 - np.maximum(0, noise(self.h, self.w, 1.0) - 2.1) * .8 * gaps, .2, 1) * (.965 + .035 * np.clip(noise(self.h, self.w, 9), -1, 1)); a = np.clip(a, 0, 1)[..., None]
        self.px = self.px * (1 - a) + (self.px * ink / 255 * .25 + ink * .75 if ink is not BLACK else ink) * a
    def out(self, alpha=None): p = self.px.clip(0, 255).astype(np.uint8); return Image.fromarray(p if alpha is None else np.dstack([p, (np.clip(alpha, 0, 1) * 255).astype(np.uint8)]), "RGB" if alpha is None else "RGBA")
def soft(mask): return gaussian_filter(mask.astype(float), .8)
def contour(mask, wide, uneven=.35):
    """A brush line around a shape, now thicker, now thinner."""
    h, w = mask.shape; d = distance_transform_edt(~mask) - distance_transform_edt(mask); t = wide * (1 + uneven * np.clip(noise(h, w, 14), -1.4, 1.4)); return np.clip(t / 2 - abs(d - wide * .15) + .5, 0, 1)
def corner(w, h, r): im = Image.new("L", (w * 2, h * 2), 0); ImageDraw.Draw(im).rounded_rectangle((1, 1, w * 2 - 2, h * 2 - 2), r * 2, fill=255); return np.asarray(im.resize((w, h), Image.LANCZOS)) / 255
def words(w, h, s, x, y, size, name="title", turn=0, within=0):
    f = font(size, name)
    while within and f.getlength(s) > within: size *= .96; f = font(size, name)
    im = Image.new("L", (w, h), 0); b = f.getbbox(s); ImageDraw.Draw(im).text((x - (b[0] + b[2]) / 2, y - (b[1] + b[3]) / 2), s, 255, f); return np.asarray(im.rotate(turn, Image.BICUBIC, center=(x, y))) > 128
def suit(w, h, k, x, y, s):
    """Spades, hearts, diamonds, clubs: `s` high, their middle at (x, y)."""
    yy, xx = np.mgrid[0:h, 0:w]; u = (xx - x) / s * 2; v = (yy - y) / s * 2
    ball = lambda a, b, r: np.hypot(u - a, v - b) < r
    stem = (abs(u) < .10 + .30 * np.clip(v - .25, 0, 1) ** 1.6) & (v > .1) & (v < .98)
    if k == 2: return (abs(u) / .74 + abs(v) / .98) ** 1 < 1
    if k == 3: return ball(0, -.50, .44) | ball(-.45, .14, .44) | ball(.45, .14, .44) | ((abs(u) < .2) & (abs(v) < .3)) | stem
    t = v if k == 1 else -v - .14; body = ball(-.42, -.38, .48) | ball(.42, -.38, .48) if k == 1 else ball(-.42, .24, .43) | ball(.42, .24, .43); tri = (t > -.20 if k == 1 else t > -.36) & (abs(u) < np.clip(((.98 if k == 1 else .84) - t) / 1.18, 0, 1) ** .86 * (.87 if k == 1 else .80)) & (t < .98)
    return body | tri if k == 1 else body | tri | stem
def keep(im, name, colours):
    """(So few inks that a picture with a palette is as good, and a quarter of the size. The game reads PNG on every machine.)"""
    im.quantize(colours, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(OUT / f"{name}.png", optimize=True)
INKS = [BLACK, RED, BLUE, GREEN]; NAMES = ["A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"]
SAYS = {0: "+3", 1: "+2", 2: "막기", 6: "아무거나", 10: "얼음", 11: "한 장 보내기", 12: "몽땅"}
W, H = 330, 462
def face(n):
    """The front of a card: number and suit large in the corner that stays free in a fan, a large figure below, and what the card does on a strip at its foot."""
    s = Sheet(W, H); joker = n >= 52; k = -1 if joker else n // 13; r = -1 if joker else n % 13; ink = RED if n == 53 else BLACK if joker else INKS[k]; says = ("+7" if n == 53 else "+5") if joker else SAYS.get(r, ""); attack = says.startswith("+")
    # What does something has a coloured ground.
    ground = np.zeros((H, W), bool); ground[14:H - 14, 14:W - 14] = True
    if says: s.press(shift(soft(ground), 2, 1) * (dots(H, W, 9, np.linspace(.10, .62, H)[:, None]) if not attack else dots(H, W, 9, np.linspace(.30, .85, H)[:, None])), YELLOW)
    art = ROOT / f"build/court-{ {10: 0, 11: 1, 12: 2, 0: 5}.get(r, {52: 3, 53: 4}.get(n, -1)) }.png"; foot = H - (78 if says else 22)
    if art.exists():
        im = Image.open(art).convert("RGBA"); z = min((W - 60) / im.width, (foot - 88) / im.height); im = im.resize((round(im.width * z), round(im.height * z)), Image.LANCZOS); a = np.asarray(im).astype(float); x0 = W - 20 - im.width if im.width < W - 100 else (W - im.width) // 2 + 14; y0 = foot - im.height; m = a[..., 3:] / 255; s.px[y0:y0 + im.height, x0:x0 + im.width] = s.px[y0:y0 + im.height, x0:x0 + im.width] * (1 - m) + a[..., :3] * m
    else:
        if joker or r in (0, 10, 11, 12): big = words(W, H, "조커" if joker else NAMES[r], W * .60, foot * .62, 190, within=210)
        else: big = suit(W, H, k, W * .60, foot * .63, 196)
        s.press(shift(soft(big), 5, 4) * np.maximum(.0 + (ink is not BLACK), dots(H, W, 8, .5)), ink if ink is not BLACK else BLUE); shade = shift(big, 5, 4) & ~shift(big, -13, -15)
        if ink is not BLACK: s.press(soft(shade) * dots(H, W, 7, .42), BLACK)
        s.press(contour(big, 11), BLACK)
        if ink is BLACK and not joker and r not in (0, 10, 11, 12): s.press(soft(big) * .96, BLACK)
    # The corner: white under it so that it can be read over anything.
    label = words(W, H, NAMES[r], 66, 74, 128, within=108) if not joker else words(W, H, "조", 62, 62, 84) | words(W, H, "커", 62, 146, 84); mark = np.zeros_like(label) if joker else suit(W, H, k, 64, 178, 76)
    under = binary_dilation(label | mark, iterations=9); s.px = np.where(soft(under)[..., None] > .5, CARD * (1 + noise(H, W, .8)[..., None] * .01), s.px)
    s.press(shift(soft(label | mark), 0, 0), ink); 
    if ink is not BLACK: s.press(shift(contour(label | mark, 3.4), -2, -2) * .9, BLACK)
    if says:
        strip = np.zeros((H, W), bool); strip[H - 80:H - 14, 14:W - 14] = True; s.press(soft(strip), RED if attack else BLUE if r in (2, 10) else BLACK); w = words(W, H, says, W / 2, H - 47, 58 if attack else 46, within=W - 60); s.px = np.where(soft(w)[..., None] > .5, CARD, s.px)
    line = np.zeros((H, W), bool); line[8:H - 8, 8:W - 8] = True; inner = np.zeros_like(line); inner[14:H - 14, 14:W - 14] = True; s.press(np.clip(soft(line & ~inner) * (1 + noise(H, W, 6) * .2), 0, 1), BLACK)
    keep(s.out(corner(W, H, 26)), f"card{n}", 72)

def label(name, w, h, rim, r):
    """A board or a label: white with a thick black uneven rim; the white slips out of the rim at two sides. (Coloured in the game: so nearly white here.)"""
    s = Sheet(w, h, np.array([250., 250., 250.])); a = corner(w - 14, h - 14, r); al = np.zeros((h, w)); al[7:h - 7, 7:w - 7] = a; m = al > .5; d = distance_transform_edt(m); t = rim * (1 + .22 * np.clip(noise(h, w, 18), -1.5, 1.5)); black = np.clip(t - d + .5, 0, 1) * (d > 0)
    low = np.clip(1 - (h - np.mgrid[0:h, 0:w][0]) / (h * .42), 0, 1); s.press(dots(h, w, 7, low * .16) * m, np.array([170., 170., 175.])); s.press(black, BLACK); s.out(soft(m)).save(OUT / f"{name}.png", optimize=True)

def logo():
    w, h = 1500, 900; im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); boxes = [("원", 330, 430, 9, YELLOW, RED), ("카", 760, 370, -3, RED, YELLOW), ("드", 1170, 440, -10, BLUE, YELLOW)]
    for ch, x, y, turn, ground, ink in boxes:
        cw, chh = 470, 620; s = Sheet(cw, chh); inner = np.zeros((chh, cw), bool); inner[26:-26, 26:-26] = True; s.press(shift(soft(inner), 5, 4), ground); g = words(cw, chh, ch, cw / 2 - 6, chh / 2 - 8, 440, within=400)
        block = np.zeros_like(g)
        for k in range(0, 30, 2): block |= shift(g, k // 2 + 1, k + 1)
        s.press(soft(binary_dilation(block | g, iterations=11)), BLACK); s.px = np.where(soft(g)[..., None] > .5, CARD, s.px); s.press(shift(soft(g), 4, 3), ink); lower = np.linspace(-.25, .75, chh)[:, None]; s.press(shift(soft(g), 4, 3) * dots(chh, cw, 11, lower), BLACK if ink is RED else RED); s.press(contour(g, 8), BLACK)
        rim = np.zeros((chh, cw), bool); rim[10:-10, 10:-10] = True; s.press(soft(rim & ~inner) * .98, BLACK); card = s.out(corner(cw, chh, 44)).rotate(turn, Image.BICUBIC, expand=True)
        sh = Image.new("RGBA", card.size, (16, 14, 22, 255)); sh.putalpha(card.split()[3].point(lambda v: v * 150 // 255)); im.alpha_composite(sh, (x - card.width // 2 + 14, y - card.height // 2 + 20)); im.alpha_composite(card, (x - card.width // 2, y - card.height // 2))
    im = im.crop(im.getbbox()); im.thumbnail((1200, 760), Image.LANCZOS); keep(im, "logo", 200)

if __name__ == "__main__":
    only = sys.argv[1:]
    if not only or "cards" in only: Pool(5).map(face, range(54))
    if not only or "labels" in only: label("bar", 640, 150, 9, 20); label("slab", 640, 800, 10, 26); label("band", 1080, 220, 0, 2)
    if not only or "logo" in only: logo()
    print({p.stem: (Image.open(p).size, p.stat().st_size // 1024) for p in sorted(OUT.glob("*")) if p.stem in ("card0", "card6", "card52", "bar", "slab", "logo")})
