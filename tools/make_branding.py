"""Draws the Far Shores banner, logo and headings, still and moving. Run from anywhere: python3 tools/make_branding.py (needs Pillow and numpy).

Everything is drawn small, pixel by pixel, and only then made larger by whole numbers. One loop is LOOP steps long; the banner is drawn twice as often.
"""
import math, os, random, sys
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'branding')
RES = os.path.join(ROOT, 'shared', 'src', 'main', 'resources')
TEXTURES = os.path.join(RES, 'assets', 'farshores', 'textures')
LOOP = 80
TAU = math.pi * 2


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64)


def mix(a, b, k):
    return np.round(a + (b - a) * k)


SKY = [rgb(c) for c in ['090d22', '0e1430', '151c42', '202553', '2f2e62', '46386d', '654671', '8c566f', 'b86d69', 'dc9266']]
SEA = [rgb(c) for c in ['23618a', '1d5179', '184268', '133457', '0f2746', '0b1c36', '081327', '060c1b']]
FAR = [rgb(c) for c in ['3a3f70', '2b3767', '222f5b', '1b2850']]
FOAM, CREST, LIP = rgb('d3eef0'), rgb('7fc0cc'), rgb('3f8aa6')
GOLD, PALE = rgb('ffd98a'), rgb('fff3cf')
CREAM, SAND, SHADE = rgb('f7ead0'), rgb('dfc7a2'), rgb('a98d86')
INK = rgb('0a0e22')
GLOW = rgb('9be8e4')

BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16.0 + 1 / 32


def bayer(w, h):
    return np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w]


class Canvas:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = np.zeros((h, w, 3))
        self.dither = bayer(w, h)
        self.ys, self.xs = np.mgrid[0:h, 0:w]

    def dot(self, x, y, c, k=1.0):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y, x] = c if k == 1 else mix(self.px[y, x], c, k)

    def line(self, x0, y0, x1, y1, c, k=1.0):
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1))
        for i in range(n + 1):
            self.dot(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c, k)

    def art(self, x, y, rows, colours):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in colours:
                    self.dot(x + i, y + j, colours[ch])

    def light(self, amount, colour, steps=(0.16, 0.34, 0.56)):
        """Lifts the picture towards a colour, in a few flat steps with a dithered edge."""
        level = np.clip(np.floor(amount * len(steps) + self.dither), 0, len(steps)).astype(int)
        k = np.array((0,) + steps)[level][..., None]
        self.px = np.round(self.px + (colour - self.px) * k)

    def halo(self, x, y, r, colour, strength=1.0, steps=(0.14, 0.3, 0.5)):
        d = np.hypot(self.xs - x, self.ys - y)
        self.light(np.clip(1 - d / r, 0, 1) * strength, colour, steps)

    def bands(self, top, bottom, ramp, soft=0.45):
        """A flat step from colour to colour, with just enough dither between them."""
        v = np.clip((self.ys - top) / (bottom - top), 0, 0.9999) * len(ramp)
        i = np.floor(v)
        f = (v - i - (1 - soft)) / soft
        i = np.clip(i + (f > self.dither * 0.999), 0, len(ramp) - 1).astype(int)
        rows = (self.ys >= top) & (self.ys < bottom)
        self.px[rows] = np.array(ramp)[i][rows]
        return i


# ---- Letters, drawn by hand

BIG = {
    'F': ['###########', '###########', '.###....###', '.###.....##', '.###......#', '.###...#...', '.###..##...', '.#######...',
          '.#######...', '.###..##...', '.###...#...', '.###.......', '.###.......', '.###.......', '#####......', '#####......'],
    'A': ['.....###.....', '.....###.....', '....#####....', '....#####....', '....#.###....', '...##.###....', '...##..###...', '...##..###...',
          '..##...###...', '..#########..', '..#########..', '..##....###..', '.##......###.', '.##......###.', '####....#####', '####....#####'],
    'R': ['##########...', '###########..', '.###....####.', '.###.....###.', '.###.....###.', '.###.....###.', '.###....####.', '.##########..',
          '.#########...', '.###..###....', '.###...###...', '.###...###...', '.###....###..', '.###....###..', '#####...#####', '#####....####'],
    'S': ['...#####.##', '..#########', '.###....###', '.###.....##', '.###......#', '.####......', '.#######...', '..########.',
          '...########', '......#####', '#.......###', '##......###', '##......###', '###....###.', '#########..', '##.#####...'],
    'H': ['#####....#####', '#####....#####', '.###......###.', '.###......###.', '.###......###.', '.###......###.', '.###......###.', '.############.',
          '.############.', '.###......###.', '.###......###.', '.###......###.', '.###......###.', '.###......###.', '#####....#####', '#####....#####'],
    'O': ['....#####....', '..#########..', '.####...####.', '.###.....###.', '###.......###', '###.......###', '###.......###', '###.......###',
          '###.......###', '###.......###', '###.......###', '###.......###', '.###.....###.', '.####...####.', '..#########..', '....#####....'],
    'E': ['###########', '###########', '.###....###', '.###.....##', '.###......#', '.###...#...', '.###..##...', '.#######...',
          '.#######...', '.###..##...', '.###...#...', '.###......#', '.###.....##', '.###....###', '###########', '###########'],
}


def words(text, font, gap=2, space=8):
    """The letters of a text as one mask."""
    parts, x, high = [], 0, len(next(iter(font.values())))
    for ch in text:
        if ch == ' ':
            x += space - gap
            continue
        parts.append((x, font[ch]))
        x += len(font[ch][0]) + gap
    mask = np.zeros((high, x - gap), dtype=bool)
    for x0, rows in parts:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                mask[j, x0 + i] |= ch == '#'
    return mask


def grown(mask, by):
    out = mask.copy()
    for dx, dy in by:
        out |= np.roll(np.roll(mask, dy, 0), dx, 1)
    return out


def title(c, x, y, lit):
    """The name. The lamp's beam brightens it as it passes."""
    mask = words('FAR SHORES', BIG)
    h, w = mask.shape
    full = np.zeros((c.h, c.w), dtype=bool)
    full[y:y + h, x:x + w] = mask
    edge = grown(full, [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (0, 2), (1, 2), (-1, 2)])
    c.px[edge] = INK
    below = np.roll(full, 1, 0) & ~full
    c.px[below] = rgb('5a4a63')
    for j in range(h):
        row = full[y + j]
        base = CREAM if j < 6 else mix(CREAM, SAND, 0.5) if j < 11 else SAND
        for i in np.nonzero(row)[0]:
            v = lit[y + j, i]
            up = not full[y + j - 1, i]
            c.px[y + j, i] = mix(mix(base, PALE, 0.7) if up else base, PALE if v > 0.3 else GOLD, 0 if v < 0.06 else 0.45 if v < 0.3 else 0.8)
            if v < 0.06:
                c.px[y + j, i] = mix(c.px[y + j, i], rgb('8f86b0'), 0.18)


# ---- Things in the picture

def stars(c, f, n, bottom, seed, keep=lambda x, y: True):
    r = random.Random(seed)
    for _ in range(n):
        x, y = r.randrange(c.w), int(r.random() ** 1.4 * bottom)
        phase, speed, size = r.random(), r.choice([1, 1, 2, 3]), r.random()
        if not keep(x, y):
            continue
        v = 0.5 + 0.5 * math.sin(TAU * (f / LOOP * speed + phase))
        tone = rgb('cfd8ef') if size > 0.35 else rgb('e9c9a8')
        c.dot(x, y, tone, 0.75 if v > 0.55 else 0.5 if v > 0.2 else 0.28)
        if size > 0.93 and v > 0.7:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                c.dot(x + dx, y + dy, tone, 0.28)


def swell(x, f, level, high=1.0):
    t = f / LOOP
    return level + high * (1.5 * math.sin(TAU * (x / 61 + t)) + 0.9 * math.sin(TAU * (x / 34 + 2 * t) + 1) + 0.5 * math.sin(TAU * (x / 19 + 3 * t) + 2))


def beam(c, f, x, y, reach, wide=11.0, start=0.0):
    """How brightly the lamp's light stands in the air, everywhere. It goes round once a loop."""
    a = TAU * (f / LOOP + start)
    side, near = math.cos(a), math.sin(a)
    dx = (c.xs - x) * (1 if side >= 0 else -1)
    along = dx / max(1e-3, reach * abs(side))
    mid = y + along * near * 7
    half = 1.2 + np.clip(along, 0, 1) * (wide + near * 4)
    out = np.clip(1 - np.abs(c.ys - mid) / half, 0, 1) ** 0.6 * np.clip(1 - along, 0, 1) ** 0.5
    out[(along <= 0) | (along >= 1)] = 0
    out *= min(1, abs(side) * 2.2) * (0.86 + 0.14 * near)
    d = np.hypot(c.xs - x, c.ys - y)
    flare = max(0.0, near) ** 5
    out = np.maximum(out, np.clip(1 - d / (5 + 17 * flare), 0, 1) * (0.75 + 0.25 * flare))
    return np.clip(out, 0, 1)


def lighthouse(c, x, base, bright):
    """Red and white bands, a green copper cap. x is its middle, base the row it stands on."""
    red, dark, white, grey = rgb('a8483f'), rgb('7a3238'), rgb('e6ddd0'), rgb('a39aa6')
    high = 32
    for j in range(high):
        y = base - 1 - j
        half = 5 if j < 7 else 4 if j < 20 else 3
        band = (j // 6) % 2 == 1
        for i in range(-half, half + 1):
            lit = i > half * 0.2 - 1
            c.dot(x + i, y, (red if lit else dark) if band else (white if lit else grey))
        c.dot(x - half, y, dark if band else rgb('7d7690'))
    for wx, wy in ((0, 9), (0, 21)):
        c.dot(x + wx, base - wy, GOLD)
        c.dot(x + wx, base - wy - 1, PALE)
    top = base - high
    for i in range(-5, 6):
        c.dot(x + i, top - 1, rgb('4a3f52'))
        c.dot(x + i, top, rgb('2f2a42'))
        if i % 2:
            c.dot(x + i, top - 2, rgb('4a3f52'))
    for j in range(2, 7):
        for i in range(-2, 3):
            c.dot(x + i, top - j, PALE if bright or abs(i) < 2 else GOLD)
        c.dot(x - 3, top - j, rgb('2f2a42'))
        c.dot(x + 3, top - j, rgb('2f2a42'))
    for j, half in enumerate((5, 4, 2, 1)):
        for i in range(-half, half + 1):
            c.dot(x + i, top - 7 - j, rgb('63b096') if i > 0 else rgb('3c7d74'))
    c.dot(x, top - 11, rgb('3c7d74'))
    c.dot(x, top - 12, rgb('63b096'))
    return top - 4


HOUSE = [
    '.......l..........',
    '......ggG.........',
    '.....gggGG........',
    '....ggggGGG.......',
    '...gggggGGGG......',
    '..ggggggGGGGG.....',
    '.gggggggGGGGGG....',
    '..wwwwwwWWWWW.....',
    '..wyywwwWyyWW.....',
    '..wyywwwWyyWW.....',
    '..wwwwwwWWWWW.....',
]


def harbor(c, x, deck, f):
    """Two houses and a pier on stilts."""
    tones = {'g': rgb('3c7d74'), 'G': rgb('2c5c62'), 'w': rgb('b9a48e'), 'W': rgb('84727b'), 'y': GOLD, 'l': rgb('63b096')}
    wood, dark = rgb('6b5560'), rgb('3a3350')
    for i in range(-2, 34):
        c.dot(x + i, deck, wood)
        c.dot(x + i, deck + 1, dark)
    c.art(x + 14, deck - 9, HOUSE[2:], tones)
    c.art(x - 1, deck - 11, HOUSE, tones)
    # A lantern at the end of the pier
    c.line(x + 32, deck - 1, x + 32, deck - 6, dark)
    c.dot(x + 31, deck - 6, GOLD)
    c.dot(x + 31, deck - 5, rgb('ff9f4f') if f % 16 < 11 else GOLD)
    return [x + i for i in (0, 9, 18, 27, 32)]


HULL = [
    'H.....................................',
    'HH..................................hh',
    'hHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHHh.',
    '.ddddddddddddddddddddddddddddddddddd..',
    '.mmmmmmmmmmlmmmmmmmmmmmmmmlmmmmmmmm...',
    '..mmmmlmmmmmmmmmmmlmmmmmmmmmmmmmm.....',
    '...ddddddddddddddddddddddddddd........',
    '....dddddddddddddddddddddddd..........',
]


UNDYED = (PALE, CREAM, SAND, SHADE)
RED = (rgb('d2604c'), rgb('bb4a41'), rgb('96373c'), rgb('6d2a37'))


def ship(c, x, y, f, tilt, sails=UNDYED):
    """Our sloop, bound to the right. x is her mast, y her waterline; tilt is how many pixels her bow is up."""
    bright, cloth, dim, dark = sails
    wood = {'h': rgb('d6a468'), 'H': rgb('b98350'), 'm': rgb('8a5c3f'), 'l': rgb('9f6d49'), 'd': rgb('5b3b36')}
    rope, spar, flag = rgb('2b2440'), rgb('6e4a3a'), rgb('c8493f')
    left = x - 20

    def put(px, py, colour, k=1.0):
        c.dot(px, py - round(tilt * (px - x) / 18), colour, k)

    for j, row in enumerate(HULL):
        for i, ch in enumerate(row):
            if ch != '.':
                put(left + i, y - 5 + j, wood[ch])
    top = y - 36
    # Shrouds and stays behind the sails
    for k in range(0, 100):
        t = k / 99
        put(int(x + 1 + 18 * t), int(top + 2 + (y - 6 - top) * t), rope)
        put(int(x - 1 - 18 * t), int(top + 1 + (y - 8 - top) * t), rope)
    belly = math.sin(TAU * f / LOOP * 2) * 0.6
    # Mainsail, behind the mast
    for j in range(0, 25):
        t = j / 24
        wide = 1 + 16.5 * t ** 0.92
        for i in range(int(wide)):
            u = i / wide
            tone = cloth if u < 0.45 + belly * 0.1 else mix(cloth, dim, 0.6) if u < 0.8 else dim
            if j % 7 == 6:
                tone = mix(tone, dark, 0.35)
            if i >= int(wide) - 1:
                tone = dark
            put(x - 2 - i, top + 4 + j, tone)
    for i in range(19):
        put(x - 1 - i, y - 7, spar)
    # Jib, before it
    for j in range(0, 22):
        t = j / 21
        lead = 2 + 14.5 * t
        lag = 2 + 1.2 * math.sin(math.pi * t) + (0.5 if belly > 0 else 0)
        for i in range(int(lag), int(lead) + 1):
            u = (i - lag) / max(1, lead - lag)
            tone = mix(cloth, bright, 0.4) if u > 0.55 else mix(cloth, dim, 0.45)
            if j % 7 == 5:
                tone = mix(tone, dark, 0.3)
            put(x + i, top + 6 + j, tone)
    for j in range(0, 32):
        put(x, top + j, spar if j % 9 else rgb('8f6549'))
        put(x - 1, top + j, rgb('4a3136')) if j > 3 else None
    wave = int(f) // 4 % 4
    for i in range(6):
        put(x + 1 + i, top + (0, 0, 1, 1, 0, 0, 1, 1, 0)[(i + wave) % 8] - 1, flag)
        if i < 4:
            put(x + 1 + i, top + (0, 0, 1, 1, 0, 0, 1, 1, 0)[(i + wave) % 8], rgb('933642'))
    put(left - 1, y - 8, rgb('2b2440'))
    put(left - 1, y - 7, PALE)
    put(left - 1, y - 6, GOLD)
    return left - 1, y - 7 - round(tilt * (left - 1 - x) / 18)


def storm(c, x, base, f):
    """A long way off, drifting: cloud, rain, and lightning twice a loop."""
    flash = {46: 1.0, 47: 0.55, 49: 0.9, 50: 0.6, 51: 0.3, 71: 0.5, 72: 0.25}.get(int(f), 0)
    r = random.Random(5)
    puffs = [(x + dx, base - dy, s) for dx, dy, s in [(-20, 13, 5), (-13, 17, 7), (-4, 21, 8), (6, 19, 7), (14, 16, 6), (21, 13, 4), (-7, 13, 7), (4, 13, 7), (13, 12, 6), (-16, 12, 5)]]
    cloud = np.zeros((c.h, c.w), dtype=bool)
    top = np.full((c.h, c.w), 99.0)
    for px, py, s in puffs:
        d = np.hypot((c.xs - px) / 1.15, c.ys - py)
        cloud |= d < s
        top = np.where(d < s, c.ys - py + s + np.abs(c.xs - px) * 0.35, top)
    cloud &= c.ys < base - 7
    # Rain
    for i in range(-19, 21):
        for j in range(7):
            k = (0.62 if abs(i) < 14 else 0.42) - (0.14 if (i * 3 + j - int(f)) % 5 == 0 else 0)
            c.dot(x + i - j // 3, base - 7 + j, rgb('33305a'), k)
    lift = 0.0 + flash * 0.5
    c.px[cloud] = mix(rgb('1c1d3b'), rgb('9aa0d0'), lift)
    rim = cloud & (top < 3)
    c.px[rim] = mix(rgb('4a4270'), rgb('cfd2f2'), flash * 0.7)
    dim = cloud & (c.ys > base - 11)
    c.px[dim] = mix(rgb('13152d'), rgb('6f76ad'), flash * 0.4)
    c.px[cloud & (c.ys == base - 8) & (c.dither < 0.7)] = mix(rgb('5a3a55'), rgb('8f86b8'), flash * 0.4)
    if flash > 0.5:
        bolt = [(3, 7), (2, 6), (2, 5), (3, 4), (4, 4), (3, 3), (2, 2), (2, 1), (1, 0)] if f < 60 else [(-9, 7), (-9, 6), (-8, 5), (-9, 4), (-10, 3), (-10, 2), (-9, 1), (-9, 0)]
        for dx, dy in bolt:
            c.dot(x + dx, base - dy, rgb('f4f3ff'))
    return flash


def whale(c, x, y, f, alpha, water, long=84):
    """The hushwhale: mostly a paler piece of water, with lights along its back."""
    t = f / LOOP
    knots = [0, .05, .16, .3, .45, .62, .78, .9, .97, 1]
    upper = [0.8, 1.2, 2.6, 5, 8, 10, 10, 8, 5, 1]
    lower = [0.8, 1.2, 2.2, 4, 7, 9, 9, 7, 4, 1]
    scale = long / 84
    alpha = round(alpha * 4) / 4
    table = [(mix(w, rgb('8fb9c6'), 0.20 * alpha), mix(w, rgb('b7dbe0'), 0.36 * alpha), mix(w, rgb('c9e4e6'), 0.27 * alpha)) for w in SEA]

    def put(px, py, kind):
        px, py = int(px), int(py)
        if alpha > 0 and 0 <= px < c.w and 0 <= py < c.h:
            c.px[py, px] = table[water[py, px]][kind]

    def bend(u):
        return 3.2 * (1 - u) ** 2 * math.sin(TAU * (2 * t) + u * 4)

    for i in range(long):
        u = i / (long - 1)
        up, down = np.interp(u, knots, upper) * scale, np.interp(u, knots, lower) * scale
        mid = y + bend(u)
        a, b = int(round(mid - up)), int(round(mid + down))
        for yy in range(a, b + 1):
            kind = 1 if yy == a else 2 if yy > b - max(1, down * 0.45) and u > 0.3 else 0
            if kind == 2 and u > 0.55 and (i % 3 == 1):
                kind = 0
            put(x + i, yy, kind)
    # Flukes, flipper, fin
    ty = y + bend(0)
    for k in range(9):
        lift = math.sin(TAU * 2 * t + 0.6)
        for s in (-1, 1):
            put(x + 2 - k * 0.55, ty + s * k * 0.55 + lift * k * 0.3, 1)
            put(x + 3 - k * 0.45, ty + s * k * 0.5 + lift * k * 0.3, 0)
            put(x + 4 - k * 0.4, ty + s * k * 0.45 + lift * k * 0.3, 0)
    fx = x + long * 0.66
    sway = math.sin(TAU * t) * 1.5
    for k in range(int(13 * scale)):
        for w in range(max(1, 5 - k // 3)):
            put(fx - k * 0.8 + w, y + 7 * scale + k * 0.62 + sway * k / 13, 1 if w == 0 else 0)
    for k in range(4):
        for w in range(5 - k):
            put(x + long * 0.34 + w, y - 5.6 * scale - k + bend(0.34), 1)
    # The eye, half shut
    ex, ey = int(x + long * 0.86), int(y + 2 * scale)
    if alpha > 0.6:
        c.dot(ex, ey, SEA[-1])
        c.dot(ex + 1, ey, SEA[-1])
        c.dot(ex, ey - 1, rgb('8fb9c6'), 0.5)
    r = random.Random(12)
    for _ in range(int(34 * scale)):
        u = 0.12 + r.random() * 0.8
        up = np.interp(u, knots, upper) * scale
        yy = y + bend(u) - up * (0.15 + 0.75 * r.random())
        v = 0.5 + 0.5 * math.sin(TAU * (t * r.choice([1, 2]) + r.random()))
        k = alpha * (0.95 if v > 0.72 else 0.6 if v > 0.35 else 0.3)
        c.dot(x + int(u * long), int(round(yy)), GLOW, round(k * 4) / 4)


BELL = [
    '....kk....',
    '...cccC...',
    '..ccccccC.',
    '.cccccccCC',
    '.crcccrcCC',
    '.ccpppccCC',
    '.cppqpccCC',
    '.ccpppccCC',
    '.crcccrcCC',
    'ggggggggGG',
]


def bell(c, x, top, y, f):
    """The diving bell on its rope, with a light in the window."""
    sway = math.sin(TAU * f / LOOP) * 1.3
    for yy in range(int(top), y):
        k = (yy - top) / max(1, y - top)
        c.dot(x + 4 + round(sway * k * k), yy, rgb('b99a6b') if yy % 3 else rgb('7f6a58'))
    bx = x + round(sway)
    c.halo(bx + 4, y + 6, 14, rgb('ffb866'), 0.7, (0.10, 0.2, 0.32))
    c.art(bx, y, BELL, {'c': rgb('c4725a'), 'C': rgb('8d4a4b'), 'r': rgb('5fa893'), 'p': GOLD, 'q': PALE, 'g': rgb('6f3a44'), 'G': rgb('552d3c'), 'k': rgb('7f6a58')})
    for n in range(4):
        t = (f / LOOP * 2 + n / 4) % 1
        by = y + 10 - t * (y + 10 - top - 3)
        c.dot(bx + 9 + n % 2 + round(math.sin(t * 9 + n) * 1.2), by, rgb('a9d9e0'), 0.7)


def rock(c, xs, top, seed, tones, lit=None):
    """Uneven ground. xs maps a column to its highest row."""
    r = random.Random(seed)
    noise = [r.random() for _ in range(512)]
    for x in range(c.w):
        t = xs(x)
        if t is None:
            continue
        t = int(round(t + (noise[x // 2 % 512] - 0.5) * 2))
        for y in range(max(0, t), c.h):
            d = y - t
            i = 0 if d == 0 else 1 if d < 3 + noise[(x * 3 + y) % 512] * 3 else 2
            ledge = noise[(y // 5 * 29 + (x + y // 2) // 9 * 7) % 512]
            if i == 2 and ledge > 0.62 and (y + int(noise[x // 4 % 512] * 2)) % 5 == 0 and noise[(x + y * 5) % 512] > 0.25:
                i = 1
            c.px[y, x] = tones[i]


def kelp(c, x, bottom, high, f, seed):
    for j in range(high):
        k = j / high
        px = x + round(math.sin(TAU * f / LOOP + seed + j * 0.22) * 2.2 * k)
        c.dot(px, bottom - j, rgb('245a58'))
        if j % 3 == 1:
            for k in (1, 2) if j < high - 3 else (1,):
                c.dot(px + (k if j % 6 == 1 else -k), bottom - j - k // 2, rgb('3c8069') if k == 1 else rgb('4f9a77'))


def lure(c, x, y, f):
    """A lamp in the dark. Lamps do not sway."""
    out = 56 <= f < 70
    dx = round(math.sin(TAU * f / LOOP * 2) * 2.4)
    dy = round(math.cos(TAU * f / LOOP * 4) * 0.8)
    body = SEA[-1]
    if not out:
        c.halo(x + dx, y + dy, 12, GLOW, 0.75, (0.10, 0.22, 0.4))
        for px, py in ((0, 0), (1, 0), (0, 1), (1, 1)):
            c.dot(x + dx + px, y + dy + py, rgb('eafff8'))
        c.line(x + dx + 1, y + dy - 1, x + 7, y - 4, rgb('1f4a5c'), 0.8)
    if 60 <= f < 67:
        # Nothing but teeth, for a moment.
        k = {60: .35, 61: .7, 65: .6, 66: .3}.get(int(f), 1)
        for i in range(0, 14, 2):
            c.dot(x - 4 + i, y + 2 - (i in (0, 12)), rgb('c9d8cf'), k)
            c.dot(x - 4 + i, y + 3, rgb('8fa69f'), k)
            c.dot(x - 3 + i, y + 8 - (i in (0, 12)), rgb('c9d8cf'), k)
            c.dot(x - 3 + i, y + 7, rgb('8fa69f'), k)


def stone(c, x, base, f):
    """The Tenth Stone."""
    r = random.Random(3)
    v = 0.5 + 0.5 * math.sin(TAU * f / LOOP)
    for j in range(27):
        half = 3 if j < 9 else 2
        for i in range(-half, half + 1):
            tone = rgb('16304a') if i > 0 else rgb('0f2239')
            if r.random() < 0.16:
                tone = mix(rgb('2d6f74'), GLOW, 0.35 if v > 0.6 else 0.18 if v > 0.25 else 0)
            c.dot(x + i, base - j, tone)


# ---- The banner

WIDE, HIGH, HORIZON, LEVEL = 256, 120, 62, 69


def banner(f):
    c = Canvas(WIDE, HIGH)
    slow = int(f)
    c.bands(0, HORIZON, SKY)
    stars(c, slow, 95, 46, 41)
    flash = storm(c, 224, HORIZON, f)
    if flash:
        near = np.clip(1 - np.hypot((c.xs - 224) / 1.6, c.ys - 50) / 40, 0, 1) * (c.ys < HORIZON)
        c.light(near * flash * 0.7, rgb('b9bdf0'), (0.1, 0.2))
    # Far water
    c.bands(HORIZON, LEVEL + 6, FAR)
    r = random.Random(9)
    for _ in range(70):
        y = HORIZON + int(r.random() ** 1.3 * 9)
        n = 2 + (y - HORIZON) // 2 + r.randrange(3)
        x, phase = r.randrange(WIDE), r.random()
        if math.sin(TAU * (slow / LOOP * r.choice([1, 2]) + phase)) > 0.1:
            warm = r.random() < 0.5 and y < HORIZON + 5
            for i in range(n):
                c.dot(x + i, y, rgb('a3646e') if warm else rgb('4b5288'), 0.8 if warm else 1)
    lamp = (37, 21)
    air = beam(c, f, lamp[0], lamp[1], 215)
    sky = air * (c.ys < HORIZON)
    c.light(sky, GOLD, (0.10, 0.2, 0.33, 0.5, 0.7))
    title(c, 96, 11, air)
    # What the lamp does to the water under it
    side = math.cos(TAU * f / LOOP)
    for y in range(HORIZON, LEVEL + 4):
        for x in range(WIDE):
            if (x - lamp[0]) * side > 0:
                k = 1 - abs(x - lamp[0]) / (215 * abs(side) + 1)
                if k > 0 and (x // 3 * 7 + y * 13 + slow // 4) % 10 < 3.2 * k:
                    c.dot(x, y, GOLD, 0.35 if k > 0.5 else 0.2)

    # The deep, from the surface down
    line = [swell(x, slow, LEVEL) for x in range(WIDE)]
    deep = Canvas(WIDE, HIGH)
    water = deep.bands(LEVEL - 4, HIGH, SEA)
    rows = np.array([int(round(v)) for v in line])
    under = c.ys >= rows[None, :]
    c.px[under] = deep.px[under]
    # Slanting light just below the surface
    shafts = np.clip(1 - (c.ys - LEVEL) / 26, 0, 1) * np.clip(np.sin((c.xs + c.ys * 0.6) / 9.0 + math.sin(TAU * f / LOOP) * 0.8) + np.sin((c.xs + c.ys * 0.6) / 23.0) - 0.7, 0, 1)
    c.light(shafts * under * 0.6, rgb('6fb4c4'), (0.08, 0.16))
    # Snow of the sea
    r = random.Random(23)
    for _ in range(34):
        x, y, p = r.randrange(WIDE), r.randrange(LEVEL + 8, HIGH - 4), r.random()
        t = (f / LOOP + p) % 1
        c.dot(x + round(math.sin(TAU * t) * 2), y + round(t * 9), rgb('7fb0c4'), 0.35 if 0.25 < t < 0.75 else 0.18)
    t = f / LOOP
    alpha = min(1, t / 0.2, (1 - t) / 0.2) if 0 < t < 1 else 0
    whale(c, 96 + round(t * 34), 93, f, max(0, alpha), water)

    # The ground
    tones = [rgb('1b4560'), rgb('123049'), rgb('0c2138')]
    kelp(c, 60, 112, 17, slow, 1)
    kelp(c, 66, 115, 12, slow, 2.2)
    stone(c, 205, 115, slow)
    rock(c, lambda x: 113 + 4 * math.sin(x / 23.0) + (7 if 150 < x < 196 else 0) - max(0, x - 236) * 0.5, 0, 4, [rgb('0f2a42'), rgb('0a1d32'), rgb('071425')])
    rock(c, lambda x: LEVEL + (2 if 18 < x < 56 else 2 + 2.2 * max(18 - x, x - 56)) if 8 <= x < 78 and LEVEL + 2.2 * max(0, 18 - x, x - 56) < HIGH else (LEVEL + 24 + (8 - x) * 2.6 if x < 8 else None), 0, 11, tones)
    kelp(c, 12, 98, 14, slow, 0.4)
    kelp(c, 71, 107, 15, slow, 3)
    lure(c, 233, 100, f)
    bell(c, 86, rows[90] + 1, 87, f)

    # Land above the water
    for y in range(LEVEL - 7, LEVEL + 3):
        for x in range(WIDE):
            half = 17 + (y - LEVEL + 7) * 0.9
            if abs(x - 37) < half and y < rows[x] + 2:
                n = (x * 31 + y * 17) % 7
                c.px[y, x] = rgb('5c5570') if y == LEVEL - 7 or (y == LEVEL - 6 and n < 2) else rgb('3a3654') if n > 1 else rgb('2a2844')
    lighthouse(c, 37, LEVEL - 7, abs(side) < 0.5)
    posts = harbor(c, 56, LEVEL - 9, f)
    for x in posts:
        for y in range(LEVEL - 7, HIGH):
            if y < rows[x]:
                c.dot(x, y, rgb('3a3350'))
            elif y < LEVEL + 22 and tuple(c.px[y, x]) not in [tuple(v) for v in tones]:
                c.dot(x, y, rgb('16324e'), 0.7)
    # A bottle, going wherever it is going
    bx = 118
    by = rows[bx] - 2
    c.art(bx, by, ['..k', '.gg', 'ggw', 'gg.'], {'k': rgb('b98350'), 'g': rgb('7fc9b4'), 'w': rgb('e8fff4')})

    # The ship, on a swell of her own
    sx = 160
    y = round((rows[sx - 12] + rows[sx] + rows[sx + 12]) / 3)
    tilt = max(-2, min(2, (rows[sx - 14] - rows[sx + 14]) * 0.9))
    lx, ly = ship(c, sx, y - 2, f, tilt)
    c.halo(lx, ly, 9, rgb('ffb866'), 0.8, (0.12, 0.26, 0.42))

    # The surface, over everything that stands in it
    warm = {x for w in (57, 58, 65, 66, 73, 74, 80, 81, 87) for x in (w, w + 1)}
    for x in range(WIDE):
        top = rows[x]
        crest = rows[max(0, x - 3)] >= top <= rows[min(WIDE - 1, x + 3)]
        v = swell(x, slow, 0)
        c.dot(x, top, FOAM if v < -1.5 else CREST if v < 0.2 else LIP)
        c.dot(x, top + 1, LIP if v < -0.4 else SEA[0])
        if x in warm and (x + slow // 4) % 4:
            c.dot(x, top, GOLD, 0.75)
            c.dot(x + (slow // 8) % 2, top + 2, GOLD, 0.4)
            c.dot(x, top + 4, GOLD, 0.2)
    bow, stern = sx + 15, sx - 19
    for i in range(7):
        if (i + slow // 2) % 4 < 3:
            c.dot(bow + i - 1, rows[bow + i - 1] - (i in (0, 1, 2)), FOAM)
    for i in range(15):
        if (i * 5 + slow // 2) % 8 < 5:
            c.dot(stern - i, rows[stern - i], FOAM if i < 9 else CREST)
    for i in range(5):
        if (i + slow // 4) % 4:
            c.dot(lx - 2 + i, rows[lx] + 1, GOLD, 0.55)
            c.dot(lx - 1 + i, rows[lx] + 3, GOLD, 0.25)
    # A current running by under her
    for start, yy, n in ((10, 5, 9), (70, 9, 7), (98, 6, 12), (40, 12, 6)):
        for k in range(2):
            x0 = (start + k * 128 - round(f / LOOP * 128)) % WIDE
            for i in range(n):
                x = (x0 + i) % WIDE
                if x > 92 and tuple(c.px[rows[x] + yy, x]) in [tuple(s) for s in SEA]:
                    c.dot(x, rows[x] + yy, rgb('8fd0da'), 0.38 if 0 < i < n - 1 else 0.2)
    return c.px


# ---- The logo: the same sea, through a porthole

def logo(f, size=80):
    c = Canvas(size, size)
    g = int(f)
    mid, level = (size - 1) / 2, 53
    c.bands(5, level + 2, SKY[1:])
    stars(c, g, 60, 44, 8)
    # A great low moon behind the sails
    mx, my, mr = 47, 28, 16.5
    d = np.hypot(c.xs - mx, c.ys - my)
    c.halo(mx, my, 31, GOLD, 0.62, (0.08, 0.16, 0.26))
    moon = d < mr
    c.px[moon] = rgb('f1d59c')
    c.px[moon & (np.hypot(c.xs - mx + 2.5, c.ys - my + 2.5) < mr - 3.5)] = rgb('fdebc0')
    for x, y, r in ((8, -8, 2.6), (12, 2, 1.8), (-4, -12, 1.7), (9, 10, 2.2), (-12, 1, 1.6), (1, -4, 2.0), (4, -14, 1.1)):
        c.px[moon & (np.hypot(c.xs - mx - x, c.ys - my - y) < r)] = rgb('e2bf86')
    rows = [int(round(swell(x * 1.3, g, level, 0.8))) for x in range(size)]
    deep = Canvas(size, size)
    water = deep.bands(level - 1, size - 5, SEA)
    under = c.ys >= np.array(rows)[None, :]
    c.px[under] = deep.px[under]
    whale(c, 16 + round(math.sin(TAU * f / LOOP) * 1.5), 64, f, 1, water, 47)
    sx = 40
    y = round((rows[sx - 10] + rows[sx] + rows[sx + 10]) / 3)
    lx, ly = ship(c, sx, y - 2, f, max(-2, min(2, (rows[sx - 13] - rows[sx + 13]) * 0.9)), RED)
    c.halo(lx, ly, 7, rgb('ffb866'), 0.8, (0.12, 0.26, 0.42))
    for x in range(size):
        v = swell(x * 1.3, g, 0)
        c.dot(x, rows[x], FOAM if v < -1.2 else CREST)
        c.dot(x, rows[x] + 1, LIP)
        if 34 < x < 58 and (x * 3 + g // 4) % 5 < 3:
            c.dot(x, rows[x] + 2 + (x + g // 8) % 5 // 2, GOLD, 0.3)
    # The rim: copper, gone green round the bolts
    d = np.hypot(c.xs - mid, c.ys - mid)
    lit = (c.xs - mid) + (c.ys - mid)
    copper = [rgb('dd9470'), rgb('c4725a'), rgb('a35a50'), rgb('7c4148')]
    ring = (d > 32.2) & (d <= 39.6)
    tone = np.clip(np.floor((lit / 56 + 0.5) * 3.2 + (d - 35.8) * 0.12 + c.dither * 0.5), 0, 3).astype(int)
    c.px[ring] = np.array(copper)[tone][ring]
    c.px[(d > 32.2) & (d <= 33.4)] = rgb('5a2f3d')
    c.px[(d > 38.7) & (d <= 39.6)] = rgb('4a2836')
    c.px[(d > 30.8) & (d <= 32.2)] = mix(INK, rgb('5a2f3d'), 0.35)
    for n in range(8):
        a = TAU * (n + 0.5) / 8
        bx, by = mid + math.cos(a) * 36, mid + math.sin(a) * 36
        near = np.hypot(c.xs - bx, c.ys - by)
        c.px[ring & (d > 33.4) & (d <= 38.7) & (near < 3.6) & (c.dither < 0.5)] = rgb('6fa38d')
        c.px[near < 2.3] = rgb('3f7f73')
        c.px[(near < 2.3) & (c.xs + c.ys < bx + by - 0.4)] = rgb('8fd0b4')
        c.dot(bx - 1, by - 1, rgb('c9f0dc'))
    return c.px


def porthole(size=80):
    ys, xs = np.mgrid[0:size, 0:size]
    return (np.hypot(xs - (size - 1) / 2, ys - (size - 1) / 2) <= 39.6).astype(np.uint8) * 255


# ---- Headings: a strip of the same evening, with something from the mod afloat at either end

SMALL = {
    'A': ['..###..', '..###..', '.##.##.', '.##.##.', '.##.##.', '##...##', '#######', '##...##', '##...##'],
    'B': ['######.', '##...##', '##...##', '##...##', '######.', '##...##', '##...##', '##...##', '######.'],
    'C': ['.#####.', '##...##', '##.....', '##.....', '##.....', '##.....', '##.....', '##...##', '.#####.'],
    'D': ['#####..', '##..##.', '##...##', '##...##', '##...##', '##...##', '##...##', '##..##.', '#####..'],
    'E': ['######', '##....', '##....', '##....', '#####.', '##....', '##....', '##....', '######'],
    'F': ['######', '##....', '##....', '##....', '#####.', '##....', '##....', '##....', '##....'],
    'G': ['.#####.', '##...##', '##.....', '##.....', '##.####', '##...##', '##...##', '##...##', '.#####.'],
    'H': ['##...##', '##...##', '##...##', '##...##', '#######', '##...##', '##...##', '##...##', '##...##'],
    'I': ['####', '.##.', '.##.', '.##.', '.##.', '.##.', '.##.', '.##.', '####'],
    'L': ['##....', '##....', '##....', '##....', '##....', '##....', '##....', '##....', '######'],
    'M': ['##....##', '###..###', '########', '##.##.##', '##.##.##', '##....##', '##....##', '##....##', '##....##'],
    'N': ['##...##', '###..##', '###..##', '####.##', '##.#.##', '##.####', '##..###', '##..###', '##...##'],
    'O': ['.#####.', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '.#####.'],
    'P': ['######.', '##...##', '##...##', '##...##', '######.', '##.....', '##.....', '##.....', '##.....'],
    'Q': ['.#####.', '##...##', '##...##', '##...##', '##...##', '##...##', '##.#.##', '##..##.', '.###.##'],
    'R': ['######.', '##...##', '##...##', '##...##', '######.', '##.##..', '##..##.', '##...##', '##...##'],
    'S': ['.#####.', '##...##', '##.....', '###....', '.#####.', '....###', '.....##', '##...##', '.#####.'],
    'T': ['########', '...##...', '...##...', '...##...', '...##...', '...##...', '...##...', '...##...', '...##...'],
    'U': ['##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '.#####.'],
    'V': ['##...##', '##...##', '##...##', '##...##', '.##.##.', '.##.##.', '.##.##.', '..###..', '..###..'],
    'W': ['##....##', '##....##', '##....##', '##....##', '##.##.##', '##.##.##', '########', '###..###', '##....##'],
    'Y': ['##...##', '##...##', '.##.##.', '.##.##.', '..###..', '..###..', '..###..', '..###..', '..###..'],
}
BEATS = 24
STRIP = (208, 26)


def thing(name):
    img = np.array(Image.open(os.path.join(TEXTURES, name + '.png')).convert('RGBA')).astype(np.float64)
    return img[:16, :16]


def strip_shape(w, h):
    shape = np.full((h, w), 255, dtype=np.uint8)
    for j, cut in enumerate((3, 2, 1)):
        shape[[j, h - 1 - j], :cut] = 0
        shape[[j, h - 1 - j], w - cut:] = 0
    return shape


def heading(f, text, left, right):
    w, h = STRIP
    c = Canvas(w, h)
    t = f / BEATS
    c.bands(0, h, SKY[1:9], 0.45)
    r = random.Random(text)
    for _ in range(26):
        x, y, p = r.randrange(w), r.randrange(h - 8), r.random()
        c.dot(x, y, rgb('cfd8ef'), 0.62 if math.sin(TAU * (t + p)) > 0.3 else 0.3)

    def level(x):
        return h - 5 + 0.9 * math.sin(TAU * (x / 52 + t)) + 0.5 * math.sin(TAU * (x / 26 + 2 * t) + 1)

    mask = words(text, SMALL, 2, 7)
    mh, mw = mask.shape
    x0, y0 = (w - mw) // 2, 7
    full = np.zeros((h, w), dtype=bool)
    full[y0:y0 + mh, x0:x0 + mw] = mask
    c.px[grown(full, [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (0, 2)])] = INK
    for j in range(mh):
        c.px[y0 + j, full[y0 + j]] = PALE if j < 2 else CREAM if j < 6 else SAND
    for name, x in ((left, 9), (right, w - 25)):
        img = thing(name)
        y = round(level(x + 8)) - 14
        lean = round((level(x + 4) - level(x + 12)) * 0.8)
        solid = img[..., 3] > 60
        bottom = int(np.nonzero(solid.any(1))[0][-1])
        for j in range(16):
            for i in range(16):
                if solid[j, i]:
                    k = img[j, i, 3] / 255
                    c.dot(x + i, y + j + (15 - bottom) - 1 + (lean if i > 7 else 0), img[j, i, :3], k)
    for x in range(w):
        top = int(round(level(x)))
        for y in range(top, h):
            c.px[y, x] = SEA[min(len(SEA) - 1, (y - top) // 2 + 1)] if y > top + 1 else LIP if y > top else FOAM if level(x) < h - 5.8 else CREST
    c.px[0, :], c.px[-1, :], c.px[:, 0], c.px[:, -1] = INK, INK, INK, INK
    for a, b in ((1, 2), (2, 1), (1, 1)):
        for y in (a, h - 1 - a):
            c.px[y, b] = c.px[y, w - 1 - b] = INK
    return c.px


HEADINGS = {
    'features': ('WHAT AWAITS YOU', 'item/message_in_a_bottle', 'item/ship_in_a_bottle'),
    'open-sea': ('THE OPEN SEA', 'item/message_in_a_bottle', 'item/heart_compass_04'),
    'harbors': ('HARBORS', 'block/cargo', 'item/harbor_chart'),
    'ship': ('A SHIP OF YOUR OWN', 'item/keel', 'item/bosuns_pipe'),
    'deep': ('THE DEEP', 'item/divers_helmet', 'item/cold_lure'),
    'storms': ('STORMS', 'item/storm_glass_3', 'item/storm_pearl'),
    'versions': ('VERSIONS', 'item/heart_compass_00', 'item/heart_compass_00'),
    'install': ('GETTING STARTED', 'item/keel', 'item/diving_bell'),
    'voyage': ('YOUR FIRST VOYAGE', 'item/heart_compass_12', 'item/message_in_a_bottle'),
    'recipes': ('RECIPES', 'block/crate', 'item/divers_helmet'),
    'commands': ('COMMANDS', 'item/conch', 'item/storm_glass_3'),
    'questions': ('QUESTIONS', 'item/black_bottle', 'item/conch'),
    'building': ('BUILDING', 'block/crate', 'item/keel'),
}


def divider(f, w=208, h=9):
    """A line of water with a small boat's light going along it. Clear above and below."""
    c = Canvas(w, h)
    c.px[:] = -1
    t = f / BEATS
    for x in range(w):
        y = 5 + 1.1 * math.sin(TAU * (x / 52 + t)) + 0.6 * math.sin(TAU * (x / 26 + 2 * t))
        edge = min(x, w - 1 - x)
        if edge < 40 and (x * 7) % 13 > edge * 13 / 40:
            continue
        top = int(round(y))
        c.dot(x, top, CREST if y > 4.4 else FOAM)
        c.dot(x, top + 1, LIP)
        if edge > 60:
            c.dot(x, top + 2, SEA[1])
    return c.px


# ---- Making files of it

def scaled(px, by):
    return np.repeat(np.repeat(px, by, 0), by, 1).astype(np.uint8)


def still(px, by, path, alpha=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img = Image.fromarray(scaled(px, by), 'RGB') if alpha is None else Image.fromarray(np.dstack([scaled(px, by), scaled(alpha[..., None], by)[..., 0]]), 'RGBA')
    colours = img.getcolors(256)
    if alpha is None and colours:
        flat = Image.new('P', img.size)
        flat.putpalette(sum((list(c) for _, c in colours), []))
        img = img.quantize(palette=flat, dither=Image.Dither.NONE)
    img.save(path, optimize=True)
    return os.path.getsize(path)


def moving(frames, by, path, ms, alpha=None):
    """One palette for all pictures, and in each only what has changed since the last."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    stack = np.stack(frames).astype(np.uint8)
    codes = stack[..., 0].astype(np.uint32) << 16 | stack[..., 1].astype(np.uint32) << 8 | stack[..., 2]
    colours, index = np.unique(codes, return_inverse=True)
    index = index.reshape(codes.shape)
    if len(colours) > 255:
        # Fold the rarest colours into their nearest neighbours.
        count = np.bincount(index.ravel())
        keep = np.argsort(-count)[:255]
        table = np.stack([colours >> 16 & 255, colours >> 8 & 255, colours & 255], 1).astype(int)
        to = np.array([np.argmin(((table[keep] - t) ** 2 * [3, 4, 2]).sum(1)) for t in table])
        index = to[index]
        table = table[keep]
        lost = len(colours) - 255
    else:
        table, lost = np.stack([colours >> 16 & 255, colours >> 8 & 255, colours & 255], 1), 0
    clear = len(table)
    palette = [int(v) for v in table.ravel()] + [0, 0, 0]
    images, before = [], None
    for picture in index:
        shown = picture.copy()
        if before is not None:
            shown[picture == before] = clear
        if alpha is not None:
            shown[alpha == 0] = clear
        before = picture
        img = Image.fromarray(np.repeat(np.repeat(shown.astype(np.uint8), by, 0), by, 1), 'P')
        img.putpalette(palette)
        img.info['transparency'] = clear
        images.append(img)
    images[0].save(path, save_all=True, append_images=images[1:], duration=ms, loop=0, transparency=clear, disposal=1, optimize=False)
    return os.path.getsize(path), len(table), lost


def moving_clear(frames, by, path, ms):
    """For pictures with holes that move: every one whole, and wiped before the next."""
    colours = sorted({tuple(int(v) for v in px) for p in frames for px in p.reshape(-1, 3) if px[0] >= 0})
    look = {c: i for i, c in enumerate(colours)}
    images = []
    for p in frames:
        index = np.array([[look.get(tuple(int(v) for v in px), len(colours)) for px in row] for row in p], dtype=np.uint8)
        img = Image.fromarray(np.repeat(np.repeat(index, by, 0), by, 1), 'P')
        img.putpalette([v for c in colours for v in c] + [0, 0, 0])
        images.append(img)
    images[0].save(path, save_all=True, append_images=images[1:], duration=ms, loop=0, transparency=len(colours), disposal=2, optimize=False)
    return os.path.getsize(path), len(colours)


# Pictures from the game for the pages, out of screenshots/. The numbers cut out a part: left, top, width.
SHOTS = {
    'ship': ('ship-evening',), 'ship-sail': ('ship-full-sail',), 'great-wave': ('ship-great-wave',),
    'harbor': ('harbor-second',), 'harbor-pier': ('harbor-walk',), 'harbor-night': ('harbor-night-1',),
    'island': ('castaway_cay-ashore',), 'lantern-isle': ('lantern_isle-night',), 'current': ('current',),
    'diving-bell': ('bell-under-water',), 'tenth-stone': ('deep-helmet',), 'lanternjaw': ('deep-lure-near', 210, 70, 640),
    'storm': ('storm-near',), 'hushwhale': ('ship-and-whale',),
}


def shots():
    os.makedirs(os.path.join(OUT, 'shots'), exist_ok=True)
    for name, (source, *part) in SHOTS.items():
        image = Image.open(os.path.join(ROOT, 'screenshots', source + '.png')).convert('RGB')
        if part:
            left, top, wide = part
            image = image.crop((left, top, left + wide, top + wide * 9 // 16)).resize((1280, 720), Image.NEAREST)
        image.save(os.path.join(OUT, 'shots', name + '.jpg'), quality=86, optimize=True, progressive=True)


def main(what):
    if 'banner' in what:
        frames = [banner(f / 2) for f in range(LOOP * 2)]
        print('banner.gif', moving(frames, 4, os.path.join(OUT, 'banner.gif'), 50))
        print('banner.png', still(frames[14], 4, os.path.join(OUT, 'banner.png')))
        # For the mod lists of Forge and NeoForge: the name, the lighthouse and the ship.
        for name in ('farshores_banner.png', 'farshores_logo.png'):
            print(name, still(frames[14][:78, 12:248], 2, os.path.join(RES, name)))
    if 'logo' in what:
        frames, shape = [logo(f) for f in range(LOOP)], porthole()
        print('logo.gif', moving(frames, 6, os.path.join(OUT, 'logo.gif'), 100, shape))
        print('logo.png', still(frames[8], 6, os.path.join(OUT, 'logo.png'), shape))
        for path in (os.path.join(RES, 'farshores_icon.png'), os.path.join(RES, 'assets', 'farshores', 'icon.png')):
            print(os.path.basename(path), still(frames[8], 2, path, shape))
    if 'headings' in what:
        for name, (text, left, right) in HEADINGS.items():
            print(name, moving([heading(f, text, left, right) for f in range(BEATS)], 3, os.path.join(OUT, 'headings', name + '.gif'), 120, strip_shape(*STRIP)))
        print('divider', moving_clear([divider(f) for f in range(BEATS)], 3, os.path.join(OUT, 'divider.gif'), 120))
    if 'shots' in what:
        shots()


if __name__ == '__main__':
    main(sys.argv[1:] or ['banner', 'logo', 'headings', 'shots'])
