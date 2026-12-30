"""Draws every Far Shores texture. Run from anywhere: python3 tools/make_textures.py (needs Pillow)."""
import math, os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'shared', 'src', 'main', 'resources', 'assets', 'farshores', 'textures')


def rgb(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def save(img, path):
    path = os.path.join(OUT, path + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def new(w=16, h=16, c=(0, 0, 0, 0)):
    return Image.new('RGBA', (w, h), c)


def art(rows, palette):
    img = new(len(rows[0]), len(rows))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in palette:
                img.putpixel((x, y), rgb(palette[ch]) if isinstance(palette[ch], str) else palette[ch])
    return img


# ---- Driftwood: pale, silvery, long-grained
WOOD = ['b9b0a2', 'c7bfb1', 'd3ccbf', 'a89f91', '968d80']


def driftwood_side():
    r = random.Random(7)
    img = new()
    for x in range(16):
        base = r.choice([0, 1, 1, 2])
        y = 0
        while y < 16:
            run = r.randint(3, 8)
            tone = max(0, min(2, base + r.choice([-1, 0, 0, 1])))
            for yy in range(y, min(16, y + run)):
                img.putpixel((x, yy), rgb(WOOD[tone]))
            y += run
    for x, y, n in [(3, 2, 6), (7, 9, 5), (12, 4, 7), (10, 0, 3), (5, 12, 4), (14, 11, 4)]:
        for i in range(n):
            img.putpixel((x, (y + i) % 16), rgb(WOOD[4 if 0 < i < n - 1 else 3]))
    return img


def driftwood_top():
    img = new()
    for x in range(16):
        for y in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5)) * 0.6 + math.hypot(x - 7.5, y - 7.5) * 0.4
            edge = x in (0, 15) or y in (0, 15)
            img.putpixel((x, y), rgb(WOOD[3] if edge else WOOD[[1, 2, 0, 2][int(d) % 4]]))
    for x, y in [(8, 7), (9, 6), (10, 5), (11, 5), (6, 9), (5, 10)]:
        img.putpixel((x, y), rgb(WOOD[4]))
    return img


def driftwood_planks():
    r = random.Random(21)
    img = new()
    joints = [4, 12, 7, 14]
    for board in range(4):
        tone = [1, 0, 2, 1][board]
        for y in range(board * 4, board * 4 + 4):
            x = 0
            while x < 16:
                run = r.randint(2, 6)
                t = max(0, min(2, tone + r.choice([-1, 0, 0, 0, 1])))
                for xx in range(x, min(16, x + run)):
                    img.putpixel((xx, y), rgb(WOOD[t]))
                x += run
        for x in range(16):
            img.putpixel((x, board * 4 + 3), rgb(WOOD[4 if r.random() < 0.75 else 3]))
        for y in range(board * 4, board * 4 + 3):
            img.putpixel((joints[board], y), rgb(WOOD[3]))
    return img


# ---- Sea glass: frosted, worn smooth, a little uneven
def sea_glass():
    r = random.Random(5)
    img = new()
    cells = [(r.randint(0, 15), r.randint(0, 15), r.choice([0, 1, 2])) for _ in range(9)]
    tones = [(126, 214, 199), (104, 196, 188), (154, 230, 212)]
    for x in range(16):
        for y in range(16):
            near = sorted((min(abs(x - cx), 16 - abs(x - cx)) ** 2 + min(abs(y - cy), 16 - abs(y - cy)) ** 2, c) for cx, cy, c in cells)
            seam = math.sqrt(near[1][0]) - math.sqrt(near[0][0]) < 0.9
            c = tones[near[0][1]]
            img.putpixel((x, y), (206, 245, 234, 205) if seam else c + (150,))
    return img


# ---- Moonbell
STEM = {'s': '3f6b52', 'S': '55876a', 'l': '4b7a5e'}


def moonbell(is_open):
    pal = dict(STEM, **({'a': 'f2fbff', 'b': 'cfe6ff', 'c': '9cc3f5', 'd': '7a9fe0', 'y': 'fff3b8'} if is_open else {'a': '8f9fc4', 'b': '7484ad', 'c': '5f6f98', 'd': '50608a', 'y': '5f6f98'}))
    if is_open:
        rows = [
            '................', '................', '......bab.......', '.....babab......', '....cbayabc.....', '....dcbybcd.....', '.....dcScd......', '..bab..S........',
            '.bayab.S..bab...', '.dcbcd.S.babab..', '...S...S.dcycd..', '...sS..S...S....', '....sS.SlSs.....', '..l..sSSs..l....', '..ll..Ss..ll....', '...l..Ss.l......']
    else:
        rows = [
            '................', '................', '................', '.......S........', '......bab.......', '......bcb.......', '......cbc.......', '.......d........',
            '...S...S...S....', '..bab..S..bab...', '..cbc..S..cbc...', '...d...S...d....', '....sS.SlSs.....', '..l..sSSs..l....', '..ll..Ss..ll....', '...l..Ss.l......']
    return art(rows, pal)


# ---- Diving bell: riveted copper gone slightly green, with a lit porthole
def bell_side():
    r = random.Random(11)
    img = new(32, 32)
    cop = ['b8694a', 'c4785a', 'ad5f42', 'cf8a6a']
    for x in range(24):
        for y in range(24):
            c = cop[1] if r.random() < 0.25 else cop[0]
            if y > 17 and r.random() < (y - 16) / 11:
                c = r.choice(['6fa08a', '5f927d', '86a588'])
            img.putpixel((x, y), rgb(c))
    for x in range(24):
        for y, c in ((0, cop[3]), (1, cop[2]), (21, '8a4a34'), (22, cop[1]), (23, '7b412d')):
            img.putpixel((x, y), rgb(c))
        if x % 4 == 1:
            img.putpixel((x, 3), rgb('e3a685'))
            img.putpixel((x, 4), rgb('8a4a34'))
            img.putpixel((x, 19), rgb('d9b08f'))
    for x in range(24):
        for y in range(24):
            d = math.hypot(x - 11.5, y - 11)
            if d < 3.6:
                img.putpixel((x, y), rgb('fff0b5' if d < 2 else 'f7d784'))
            elif d < 4.9:
                img.putpixel((x, y), rgb('7b412d' if y > 11 else 'e3a685'))
    return img


def bell_top():
    r = random.Random(12)
    img = new(32, 32)
    for x in range(24):
        for y in range(24):
            d = max(abs(x - 11.5), abs(y - 11.5))
            c = 'c4785a' if int(d) % 6 == 5 else r.choice(['b8694a', 'b8694a', 'ad5f42', '9c7a62'])
            img.putpixel((x, y), rgb(c))
    return img


def bell_glow():
    img = new()
    for x in range(16):
        for y in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            img.putpixel((x, y), rgb('fff6cf' if d < 4 else 'ffe39a' if d < 6.5 else 'e0b45e'))
    return img


def rope():
    img = new()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), rgb(['c8b083', 'b49a6c', '94794f', 'b49a6c'][(x + y) % 4]))
    return img


def bell_float():
    img = new()
    for y in range(16):
        for x in range(16):
            stripe = (x // 4) % 2 == 0
            c = 'd9553f' if stripe else 'efe6d6'
            if y in (0, 15):
                c = 'b23f2e' if stripe else 'cfc4b0'
            img.putpixel((x, y), rgb(c))
    return img


# ---- Items
def message_bottle():
    pal = {'k': '6b4a2f', 'K': '8d6644', 'o': rgb('4f8f8a'), 'g': rgb('a9dcd3', 200), 'w': 'e9fbf6', 'p': 'f0e2bd', 'q': 'd3bf90', 'r': 'b5493a'}
    return art([
        '................', '...........kK...', '..........kKKk..', '.........oggk...', '........ogwgo...', '.......oggwo....', '.....oogggoo....', '....ogwppqgo....',
        '...ogwpqpprgo...', '...ogpppqpqgo...', '..ogwpqpprqgo...', '..oggppqpqgo....', '..ogggpqqggo....', '...ogggggoo.....', '....ooooo.......', '................'], pal)


def bell_icon():
    pal = {'d': '7b412d', 'c': 'b8694a', 'C': 'cf8a6a', 'h': 'e3a685', 'y': 'fff0b5', 'Y': 'f7d784', 'g': '6fa08a', 'r': 'c8b083', 'R': '94794f'}
    return art([
        '.......rR.......', '.......rR.......', '......dddd......', '.....dhCCcd.....', '....dhCCccccd...', '...dhCCccccccd..', '...dCCdddcccd...', '..dhCdYyYdcccd..',
        '..dhCdyyydcccd..', '..dCCdYyYdcccd..', '..dCCcdddccccd..', '..dCcccccccccd..', '..dgcCcgcccgcd..', '.dhhCCCCcccccdd.', '.dddddddddddddd.', '................'], pal)


CASE = [
    '................', '.....dddddd.....', '...ddhhhhhhdd...', '..dhhmmmmmmhhd..', '..dhmnnnnnnmcd..', '.dhmnnnnnnnnmcd.', '.dhmnnnnnnnnmcd.', '.dhmnnnnnnnnmcd.',
    '.dhmnnnnnnnnmcd.', '.dhmnnnnnnnnmcd.', '.dcmnnnnnnnnmcd.', '..dcmnnnnnnmcd..', '..dccmmmmmmccd..', '...ddccccccdd...', '.....dddddd.....', '................']


def compass(frame):
    lit = frame is not None
    img = art(CASE, {'d': '1f3a44', 'h': '7fb5ab', 'c': '4d8580', 'm': '2b5560', 'n': '16303b' if lit else '14262e'})
    if lit:
        a = frame / 32 * math.pi * 2
        dx, dy = -math.sin(a), math.cos(a)
        for i in range(0, 9):
            t = i / 2
            x, y = int(round(7.5 + dx * t)), int(round(7.5 + dy * t))
            img.putpixel((x, y), rgb('b9f6ff' if t > 2 else '5fd0f0'))
        for i in range(1, 5):
            t = i / 2
            img.putpixel((int(round(7.5 - dx * t)), int(round(7.5 - dy * t))), rgb('35708a'))
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        img.putpixel((x, y), rgb('3f8fd8' if lit else '2f5570'))
    if lit:
        img.putpixel((7, 7), rgb('d6f4ff'))
    return img


# ---- Particles and map mark
def current(variant):
    img = new(32, 32)
    r = random.Random(40 + variant)
    for y, x0, x1, power in [[(15, 1, 30, 225), (16, 9, 24, 120)], [(13, 8, 28, 205), (18, 2, 17, 150)], [(16, 0, 31, 190), (11, 16, 27, 110)]][variant]:
        for x in range(x0, x1 + 1):
            along = (x - x0) / (x1 - x0)
            a = int(power * math.sin(math.pi * along) ** 0.6)
            img.putpixel((x, y), (214, 250, 246, max(0, a - r.randint(0, 25))))
    return img


def gull(frame):
    wings = [
        ['................', '................', '................', '................', '................', '.gww........wwg.', 'g..www....www..g', '.....wwwwww.....', '......wwww......', '.......gg.......'],
        ['................', '................', '................', '..gg........gg..', '.g.ww......ww.g.', '....ww....ww....', '.....ww..ww.....', '.....wwwwww.....', '......wwww......', '.......gg.......'],
        ['................', '................', '................', '................', '................', '................', '......wwww......', '..wwwwwwwwwwww..', 'gww...wwww...wwg', '.......gg.......'],
        ['................', '................', '................', '................', '................', '................', '......wwww......', '....wwwwwwww....', '..www.wwww.www..', '.gw....gg....wg.']]
    return art(wings[frame] + ['................'] * 6, {'w': 'f7f9fa', 'g': '8d979e'})


def island_mark():
    return art(['........', '..gGg...', '.gGgGg..', '..gtg...', '...t....', '.ssTss..', 'sssssss.', '.wwwww..'], {'g': '3f8a4b', 'G': '58ab62', 't': '6e4c2c', 'T': '6e4c2c', 's': 'e8d28f', 'w': '3c6fb0'})


# ---- The deep
SKIN = ['171b22', '1d232b', '232b33', '12151b', '2b343a']


class Boxes:
    """Paints a model texture box by box, using the game's own layout for each box."""

    def __init__(self, w, h, seed):
        self.img, self.r = new(w, h), random.Random(seed)

    def face(self, x, y, w, h, paint):
        for i in range(w):
            for j in range(h):
                c = paint(i, j, w, h)
                if c:
                    self.img.putpixel((x + i, y + j), c)

    def box(self, u, v, w, h, d, paint, **other):
        spots = {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}
        for name, spot in spots.items():
            self.face(*spot, other.get(name, paint))

    def skin(self, i, j, w, h):
        c = self.r.choice(SKIN[:3] if self.r.random() < 0.85 else SKIN)
        return rgb(c)


def lanternjaw():
    b = Boxes(128, 64, 77)
    skin = b.skin

    def belly(i, j, w, h):
        return rgb(b.r.choice(['39434a', '414c52', '343d44']))

    def flank(i, j, w, h):
        # A faint row of scars and spots, paler towards the belly.
        if j > h - 4 and b.r.random() < 0.6:
            return belly(i, j, w, h)
        return rgb('46616a') if j == h // 2 and i % 4 == 1 else skin(i, j, w, h)

    b.box(0, 0, 14, 13, 16, skin, bottom=belly, left=flank, right=flank)

    def gum(i, j, w, h):
        return rgb(b.r.choice(['5b2a35', '4a222c', '64303b']))

    def cheek(i, j, w, h):
        if 3 <= i <= 5 and 3 <= j <= 5:
            return rgb('0a0c10') if i == 4 and j == 4 else rgb('566a70')
        return skin(i, j, w, h)

    b.box(0, 29, 16, 10, 9, skin, bottom=gum, left=cheek, right=cheek)
    b.box(0, 48, 16, 4, 10, skin, top=gum, bottom=belly)
    b.box(64, 0, 8, 8, 9, skin, bottom=belly)

    def fin(i, j, w, h):
        ray = i % 3 == 0 or j % 5 == 0
        ragged = b.r.random() < 0.3 and (j in (0, h - 1) or i in (0, w - 1))
        return None if ragged else rgb('2e3a42' if ray else '1b2229')

    b.box(64, 18, 0, 16, 9, fin)
    b.box(98, 0, 0, 6, 12, fin)
    b.box(84, 20, 8, 0, 8, fin)

    def stem(i, j, w, h):
        return rgb('2a3239' if j % 2 else '333d45')

    b.box(64, 44, 1, 11, 1, stem)
    b.box(70, 44, 1, 1, 9, stem)
    b.box(92, 44, 5, 5, 5, lambda i, j, w, h: rgb('3b5054' if i in (0, w - 1) or j in (0, h - 1) else '4a666a'))

    def teeth(lengths, up):
        """Needles of uneven length, rooted at the top edge or the bottom one."""
        def paint(i, j, w, h):
            tall = lengths[i]
            along = h - j if up else j + 1
            return rgb('f1f3e4' if along == tall else 'd3d8c6' if along > 1 else '9aa294') if along <= tall else None
        return paint

    upper = [4, 0, 2, 0, 5, 0, 3, 0, 1, 4, 0, 2, 0, 5]
    lower = [0, 5, 0, 3, 0, 1, 0, 5, 0, 0, 4, 0, 3, 0]
    for face in (0, 14):
        b.face(64 + face, 56, 14, 5, teeth(upper, False))
        b.face(96 + face, 56, 14, 5, teeth(lower, True))
    return b.img


def lanternjaw_lure():
    b = Boxes(128, 64, 1)
    # The same colours as the game's own underwater lamps, on purpose.
    b.box(92, 44, 5, 5, 5, lambda i, j, w, h: rgb('9fc9c0' if i in (0, w - 1) and j in (0, h - 1) else 'cfe8df' if i in (0, w - 1) or j in (0, h - 1) else 'f4fffa'))
    return b.img


def lanternjaw_eyes():
    img = new(128, 64)
    for x0 in (0, 9 + 16):
        for i in (3, 4, 5):
            for j in (3, 4, 5):
                if not (i == 4 and j == 4):
                    img.putpixel((x0 + i, 29 + 9 + j), rgb('2f5a52'))
    return img


def cold_lantern():
    img = new()
    for x in range(16):
        for y in range(16):
            cage = x in (0, 7) or y in (0, 9) or (y == 5)
            if x < 8 and y < 10:
                img.putpixel((x, y), rgb('b8694a' if cage and (x + y) % 3 else 'cf8a6a' if cage else 'dff6ee' if 2 < x < 5 and 1 < y < 9 else 'a9dcd3'))
            elif x >= 8 and y < 8:
                img.putpixel((x, y), rgb('ad5f42' if x in (8, 15) or y in (0, 7) else 'c4785a'))
            elif y >= 10:
                img.putpixel((x, y), rgb(['b8694a', 'cf8a6a', 'ad5f42'][(x + y) % 3]))
    return img


def black_bottle():
    pal = {'k': '6b2a2a', 'K': '8d3d3a', 'o': '14181f', 'g': rgb('2b3440', 235), 'w': '7f98a8', 'p': 'b9a984', 'q': '93845f', 'r': '3f8f8a'}
    return art([
        '................', '...........kK...', '..........kKKk..', '.........oggk...', '........ogwgo...', '.......oggwo....', '.....oogggoo....', '....ogwggggo....',
        '...ogwgpqggo....', '...oggpqpggo....', '..ogwpqrpqgo....', '..oggqprqpgo....', '..ogggpqpggo....', '...ogggggoo.....', '....ooooo.......', '................'], pal)


def helmet_icon():
    pal = {'d': '7b412d', 'c': 'b8694a', 'C': 'cf8a6a', 'h': 'e3a685', 'g': '7ed6c7', 'G': 'c5f1e8', 'b': '3f8f8a'}
    return art([
        '................', '.....dddddd.....', '....dhhCCccd....', '...dhCCcccccd...', '..dhCdddddccd...', '..dCdGGgggdccd..', '..dCdGgggbdccd..', '.ddCdggggbdccdd.',
        '.dhCdgggbbdccCd.', '.ddCcdddddcccdd.', '..dCcccccccccd..', '..ddddddddddddd.', '.dhCCCcccccccccd', '.dCdhdccdhdccdcd', '..dddddddddddd..', '................'], pal)


def lure_icon():
    pal = {'s': '333d45', 'S': '4b5963', 'a': '9fc9c0', 'b': 'cfe8df', 'c': 'f4fffa', 'o': '3b5054'}
    return art([
        '................', '..SS............', '..sSS...........', '...sSS..........', '....sSS.........', '.....sSS........', '......sSS.......', '.......sSoo.....',
        '........oabao...', '.......oabcbao..', '.......obcccbo..', '.......obcccbo..', '.......oabcbao..', '........oabao...', '.........ooo....', '................'], pal)


def conch():
    pal = {'o': '5c3b33', 'a': 'f4d9c3', 'b': 'e6b79a', 'c': 'cf8f78', 'p': 'e88f93', 'P': 'c9636f', 'w': 'fdf3e6'}
    return art([
        '................', '............oo..', '..........oocao.', '........oobcao..', '......oocbaao...', '.....owabcbao...', '....owaabbcbo...', '...owaaabbccbo..',
        '..owaaabbpPcco..', '..oaaabbpPPcco..', '..oaabbppPPco...', '..oabbppPPPco...', '...obbppPPco....', '....ocbpPco.....', '.....ooooo......', '................'], pal)


def spawn_egg():
    img = new()
    r = random.Random(3)
    for x in range(16):
        for y in range(16):
            d = ((x - 7.5) / 5.2) ** 2 + ((y - 8.6) / (6.6 if y < 8.6 else 5.4)) ** 2
            if d < 1:
                img.putpixel((x, y), rgb('0e1116' if d > 0.8 else r.choice(['1d232b', '232b33', '1d232b', '2e3a42'])))
    for x, y in [(6, 4), (9, 6), (5, 8), (10, 10), (7, 11)]:
        img.putpixel((x, y), rgb('cfe8df'))
        img.putpixel((x + 1, y), rgb('9fc9c0'))
    return img


def helmet_worn():
    """The usual 64x32 armour layout. Only the head is used."""
    b = Boxes(64, 32, 9)

    def copper(i, j, w, h):
        edge = i in (0, w - 1) or j in (0, h - 1)
        return rgb('8a4a34' if edge else b.r.choice(['b8694a', 'b8694a', 'c4785a']))

    def window(i, j, w, h):
        d = max(abs(i - 3.5), abs(j - 3.5))
        return None if d < 2 else rgb('e3a685' if d < 3 and j < 4 else '7b412d' if d < 3 else 'b8694a')

    def side(i, j, w, h):
        d = math.hypot(i - 3.5, j - 3.5)
        return rgb('a9dcd3') if d < 1.3 else rgb('7b412d') if d < 2.4 else copper(i, j, w, h)

    b.box(0, 0, 8, 8, 8, copper, front=window, left=side, right=side)
    # The outer layer: a collar and a crest, standing slightly proud.
    b.box(32, 0, 8, 8, 8, lambda i, j, w, h: rgb('cf8a6a' if j == h - 2 else '9c5138') if j >= h - 2 else None,
          top=lambda i, j, w, h: rgb('cf8a6a') if 3 <= i <= 4 else None, bottom=lambda i, j, w, h: None)
    return b.img


def effect_icon():
    pal = {'a': '2f7f8f', 'b': '5fc0c0', 'c': 'c8f4ec', 'w': 'ffffff'}
    return art([
        '..................', '..................', '..................', '.......cccc.......', '.....ccwwwwcc.....', '....cwwbbbbwwc....', '...cwbb....bbw....', '...cbb.......b....', '..cwb.............',
        '..cbb.......cccc..', '..cba.....ccwwwwc.', '.cwba....cwwbbbbc.', '.cbbaa..cwbbaaab..', '.cbbbaaaabbaaa....', 'cwbbbbbbbbbaaaaaaa', 'bbbbbbbbbbbbbbbbbb', 'aaaaaaaaaaaaaaaaaa', '..................'], pal)


def trench_mark():
    return art(['........', '.dddddd.', 'dkkddkkd', 'dkkkkkkd', '.dkcckd.', '..dkkd..', '...dd...', '........'], {'d': '24506e', 'k': '0d1722', 'c': 'cfe8df'})


# ---- The harbors
PLANK = ['c9bda6', 'bfb29a', 'd3c8b3', 'b5a78e']


def crate(boards, frame, mark):
    """A nailed box: boards inside a frame, with a cross brace and something stencilled on it."""
    r = random.Random(5)
    img = new()
    for x in range(16):
        for y in range(16):
            edge = x in (0, 1, 14, 15) or y in (0, 1, 14, 15)
            rim = x in (0, 15) or y in (0, 15)
            c = frame[2] if rim else r.choice(frame[:2]) if edge else r.choice(boards[:3])
            if not edge and y % 4 == 1:
                c = boards[3]
            if not edge and x == y:
                c = frame[0]
            if (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
                c = '4b4238'
            img.putpixel((x, y), rgb(c))
    for x, y, c in mark:
        img.putpixel((x, y), rgb(c))
    return img


CRATE_BOARDS, CRATE_FRAME = ['a8957a', '9f8c71', 'b19e83', '86745c'], ['8a765a', '826f54', '6b5a43']


def crate_plain():
    return crate(CRATE_BOARDS, CRATE_FRAME, [])


def crate_cargo():
    anchor = [(10, 4), (9, 5), (11, 5), (10, 6), (10, 7), (10, 8), (10, 9), (8, 8), (12, 8), (8, 9), (9, 10), (10, 10), (11, 10), (12, 9), (9, 6), (11, 6)]
    return crate(CRATE_BOARDS, CRATE_FRAME, [(x, y, '3a4a5c') for x, y in anchor])


def crate_fresh():
    r = random.Random(8)
    ice = [(x, y, r.choice(['d9f1f5', 'bfe3ec', 'eefafc'])) for x in range(2, 14) for y in range(2, 5) if y < 4 or r.random() < 0.6]
    drops = [(4, 7, 'bfe3ec'), (4, 8, 'd9f1f5'), (11, 6, 'bfe3ec'), (8, 9, 'd9f1f5')]
    return crate(['b3c2bd', 'a8b8b4', 'bccbc6', '8c9e9a'], ['6f8f94', '67868b', '4e6b70'], ice + drops)


def crate_sealed():
    wax = [(7, 6, '8c2f35'), (8, 6, 'a83d42'), (6, 7, '8c2f35'), (7, 7, 'c25a5b'), (8, 7, 'a83d42'), (9, 7, '7a262c'), (6, 8, 'a83d42'), (7, 8, 'a83d42'), (8, 8, '8c2f35'), (9, 8, '7a262c'), (7, 9, '7a262c'), (8, 9, '7a262c')]
    rope = [(x, 5, 'b8a777') for x in range(16)] + [(x, 10, 'a39263') for x in range(16)] + [(5, y, 'b8a777') for y in range(16)] + [(10, y, 'a39263') for y in range(16)]
    return crate(['3d4450', '363c47', '454d5a', '282d36'], ['2c313a', '272b33', '1b1e24'], rope + wax)


def lighthouse_lamp():
    """Left half: a lens of stacked rings, brass top and bottom. Right half: the brass itself."""
    img = new(32, 16)
    for y in range(16):
        for x in range(12):
            if y < 2 or y > 13:
                c = 'b88a3e' if (x + y) % 3 else 'd6a955'
            else:
                mid = abs(y - 7.5)
                ring = (y % 3 == 0)
                c = 'fffbe8' if mid < 1.6 and 2 < x < 9 else 'ffe9ab' if not ring else 'e9c878'
                if x in (0, 11):
                    c = 'b88a3e'
            img.putpixel((x, y), rgb(c))
        for x in range(16, 28):
            y2 = y
            if y2 < 12:
                edge = x in (16, 27) or y2 in (0, 11)
                img.putpixel((x, y), rgb('9a7032' if edge else 'c79a4a' if (x + y) % 4 else 'd6a955'))
    return img


def lighthouse_beam():
    img = new(32, 4)
    for x in range(32):
        d = abs(x - 15.5) / 15.5
        a = int(255 * (1 - d) ** 1.6)
        for y in range(4):
            img.putpixel((x, y), (255, 255, 255, a))
    return img


def lighthouse_glow():
    img = new(32, 32)
    for x in range(32):
        for y in range(32):
            d = min(1, math.hypot(x - 15.5, y - 15.5) / 15.5)
            img.putpixel((x, y), (255, 255, 255, int(255 * (1 - d) ** 2.2)))
    return img


def harbormaster():
    """The villager layout: a navy coat, a brass-badged cap, a grey beard, and weather."""
    b = Boxes(64, 64, 21)
    r = b.r
    skin = lambda i, j, w, h: rgb(r.choice(['b98a68', 'b08262', 'bf906e']))
    beard = ['c9c7c0', 'bdbab2', 'd6d4cd']

    def face(i, j, w, h):
        if j >= 7 and (j >= 8 or i in (0, 1, 6, 7)):
            return rgb(r.choice(beard))
        if j == 4 and i in (1, 2, 5, 6):
            return rgb('eeeeea' if i in (1, 6) else '3d6a80')
        if j == 3 and i in (1, 2, 5, 6):
            return rgb('b5b2aa')
        return skin(i, j, w, h)

    def side(i, j, w, h):
        near = i > w - 4 if side.right else i < 3
        return rgb(r.choice(beard)) if j >= 7 and near or j in (3, 4, 5) and not near else skin(i, j, w, h)

    side.right = True
    right = lambda i, j, w, h: side(i, j, w, h)
    b.box(0, 0, 8, 10, 8, skin, front=face, back=lambda i, j, w, h: rgb(r.choice(beard)) if j < 7 else skin(i, j, w, h), right=right)
    side.right = False
    b.face(16, 8, 8, 10, side)
    b.box(24, 0, 2, 4, 2, lambda i, j, w, h: rgb(r.choice(['a87657', 'b37f5f'])))

    # The cap sits in the hat layer: only its top four rows are drawn.
    navy = ['1f2c42', '24334c', '1b2739']

    def cap(i, j, w, h):
        return rgb('0f1520') if j == 3 else rgb(r.choice(navy)) if j < 3 else None

    def cap_front(i, j, w, h):
        if j in (1, 2) and i in (3, 4):
            return rgb('e0b95a' if j == 1 else 'c79a4a')
        return rgb('0f1520') if j in (3, 4) else rgb(r.choice(navy)) if j < 3 else None

    b.box(32, 0, 8, 10, 8, cap, front=cap_front, top=lambda i, j, w, h: rgb(r.choice(navy)), bottom=lambda i, j, w, h: None)

    coat = lambda i, j, w, h: rgb(r.choice(navy))
    jersey = lambda i, j, w, h: rgb(r.choice(['d9d4c6', 'cfcaba']) if j % 2 else 'b9b3a2')
    b.box(16, 20, 8, 12, 6, jersey)

    def coat_front(i, j, w, h):
        if i in (3, 4) and j < 4:
            return jersey(i, j, w, h)
        if i in (2, 5) and j in (5, 8, 11):
            return rgb('e0b95a')
        return rgb('151e2d') if i == 4 and j >= 4 else coat(i, j, w, h)

    b.box(0, 38, 8, 20, 6, lambda i, j, w, h: coat(i, j, w, h) if j < 18 else rgb('151e2d'), front=lambda i, j, w, h: coat_front(i, j, w, h) if j < 18 else rgb('151e2d'),
          top=coat, bottom=lambda i, j, w, h: None)
    b.box(44, 22, 4, 8, 4, lambda i, j, w, h: rgb('c79a4a') if j == 6 else coat(i, j, w, h))
    b.box(40, 38, 8, 4, 4, coat)
    b.box(0, 22, 4, 12, 4, lambda i, j, w, h: rgb('14110f' if j > 7 else r.choice(['3b3f47', '363a42'])))
    return b.img


def harbor_chart():
    pal = {'r': '7a5a3a', 'R': '95704a', 'p': 'd8c79a', 'P': 'e8dab4', 'q': 'bda973', 'b': '3a6a86', 's': 'a83d42'}
    return art([
        '................', '...........rr...', '..........rPPr..', '.........pPPpR..', '........pPPpqr..', '.......pPPpq....', '......pbPpq.....', '.....sPPpq......',
        '....pssbq.......', '...pPPpq........', '..rPPpq.........', '..RpPq..........', '...rrq..........', '................', '................', '................'], pal)


def harbormaster_egg():
    img = spawn_egg()
    navy, brass = ['1f2c42', '24334c', '2b3b57'], 'e0b95a'
    r = random.Random(4)
    for x in range(16):
        for y in range(16):
            c = img.getpixel((x, y))
            if c[3]:
                img.putpixel((x, y), rgb('131b29') if sum(c[:3]) < 70 and (x in (2, 3, 12, 13) or y in (2, 13)) else rgb(r.choice(navy)))
    for x, y in [(6, 5), (9, 5), (6, 8), (9, 8), (6, 11), (9, 11)]:
        img.putpixel((x, y), rgb(brass))
    return img


def harbor_mark():
    return art(['...yy...', '..yWWy..', '..rrrr..', '..wwww..', '..rrrr..', '..wwww..', '.bwwwwb.', '.bbbbbb.'], {'y': 'e0b95a', 'W': 'fff6d0', 'r': 'a8523f', 'w': 'f0ece2', 'b': '2f5f7a'})


# ---- Storms
def storm_glass(level):
    """The same bottle four times: clear, then feathers at the bottom, then half full of them, then white."""
    pal = {'c': 'b8694a', 'C': 'e3a685', 'd': '7b412d', 'o': '3d5a66', 'g': rgb('a9d3dc', 210), 'w': 'eaf7f9', 'n': rgb('7fb4c4', 225), 's': rgb('4f7486', 235)}
    img = art([
        '......cCd.......', '......cCd.......', '.....cCCcd......', '......ogo.......', '.....ogggo......', '....ogwgggo.....', '....owggggo.....', '....owggggo.....',
        '....owggggo.....', '....owggggo.....', '....ogggggo.....', '....ogggggo.....', '....ogggggo.....', '.....ogggo......', '....cCCCCcd.....', '...ddddddddd....'], pal)
    img = shift(img, 1, 0)
    r = random.Random(12)
    tops = [14, 11, 8, 4][level]
    for y in range(4, 14):
        for x in range(16):
            if img.getpixel((x, y))[:3] in (rgb('a9d3dc')[:3], rgb('eaf7f9')[:3]):
                if level == 3:
                    img.putpixel((x, y), rgb(r.choice(['f4fbfc', 'dcebf0', 'c3d9e2', '9db8c6'])))
                elif y >= tops:
                    # Crystals like fern leaves, thinning towards the top.
                    leaf = (x + y) % 2 == 0 or y > tops + 2
                    img.putpixel((x, y), rgb('f4fbfc') if leaf else rgb('8fb9c8', 225))
    return img


def shift(img, dx, dy):
    out = new(*img.size)
    out.paste(img, (dx, dy))
    return out


def storm_pearl():
    img = new()
    for x in range(16):
        for y in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = math.hypot(dx, dy)
            if d > 5.6:
                continue
            # A storm in small: arms winding in to a still, bright middle.
            arm = math.sin(math.atan2(dy, dx) * 2 + d * 1.25)
            c = 'f7fdff' if d < 1.6 else 'c9dfe8' if arm > 0.35 else '7d98aa' if arm > -0.4 else '4d6377'
            if d > 4.7:
                c = '34465a' if dx + dy > -2 else '6d8799'
            img.putpixel((x, y), rgb(c))
    for x, y in [(4, 4), (5, 3), (4, 5)]:
        img.putpixel((x, y), rgb('ffffff'))
    return img


def stillness_icon():
    pal = {'a': '4d7f92', 'b': '9cc9d4', 'w': 'f7fdff', 'g': '6f8ea0'}
    return art([
        '..................', '..................', '......gggggg......', '....gg......gg....', '...g..........g...', '..g....wwww....g..', '..g...wwwwww...g..', '.g....wwwwww....g.', '.g....wwwwww....g.',
        '.g.....wwww.....g.', '..................', '..bbbbbbbbbbbbbb..', '..................', '....aaaaaaaaaa....', '..................', '......bbbbbb......', '..................', '..................'], pal)


def spray(variant):
    img = new(32, 32)
    r = random.Random(90 + variant)
    for y, x0, x1, power in [[(15, 3, 29, 235), (17, 0, 14, 120)], [(14, 6, 31, 210), (16, 2, 20, 170)], [(16, 1, 24, 230), (13, 14, 28, 110)]][variant]:
        for x in range(x0, x1 + 1):
            along = (x - x0) / (x1 - x0)
            a = int(power * along ** 0.8 * (1 if along < 0.9 else 0.7))
            if r.random() < 0.88:
                img.putpixel((x, y), (232, 242, 246, max(0, a - r.randint(0, 40))))
    return img


def smooth_noise(seed, w, h, cell):
    """Soft value noise that repeats across its width."""
    r = random.Random(seed)
    cols, rows = w // cell, h // cell + 2
    grid = [[r.random() for _ in range(cols)] for _ in range(rows)]
    ease = lambda t: t * t * (3 - 2 * t)

    def at(x, y):
        gx, gy = x / cell, y / cell
        ix, iy = int(gx), int(gy)
        fx, fy = ease(gx - ix), ease(gy - iy)
        a = grid[iy][ix % cols] * (1 - fx) + grid[iy][(ix + 1) % cols] * fx
        b = grid[iy + 1][ix % cols] * (1 - fx) + grid[iy + 1][(ix + 1) % cols] * fx
        return a * (1 - fy) + b * fy
    return at


# v = 0 is the foot of the face, v = 1 the end of the back. The crest falls where the face ends.
CREST = 7.5 / 18.5


def great_wave():
    """Grey, to be given the colour of whatever sea it rises from."""
    img = new(128, 256)
    broad, fine = smooth_noise(5, 128, 256, 32), smooth_noise(6, 128, 256, 8)
    for y in range(256):
        v = y / 255
        crest = math.exp(-((v - CREST) / 0.11) ** 2)
        for x in range(128):
            # Long bands lying along the crest, like the game's own water but drawn out.
            band = math.sin(y * 0.42 + broad(x, y) * 7)
            t = 0.50 + 0.10 * band + 0.16 * (fine(x, y) - 0.5) + 0.26 * crest
            t = round(t * 14) / 14
            g = int(255 * max(0.3, min(1, t)))
            img.putpixel((x, y), (g, g, min(255, int(g * 1.04)), 255))
    return img


def great_wave_foam():
    img = new(128, 256)
    broad, fine, r = smooth_noise(15, 128, 256, 16), smooth_noise(16, 128, 256, 4), random.Random(3)
    for y in range(256):
        v = y / 255
        for x in range(128):
            # Thick along the crest, spilling some way down the face, torn into streaks down the back.
            face = max(0, 1 - abs(v - CREST) / (0.13 if v < CREST else 0.07))
            torn = 0.42 if v > CREST and v < 0.8 else 0
            level = face * 1.15 + torn * (1 - v) - 0.55 * broad(x, y) - 0.45 * fine(x, y)
            streak = v > CREST and broad(x, y // 5) > 0.72 and fine(x, y) > 0.5 and v < 0.85
            if level > 0.12 or streak and r.random() < 0.6:
                c = 'f4f8f9' if level > 0.42 else 'dce7ea' if level > 0.22 else 'b9cdd4'
                img.putpixel((x, y), rgb(c))
    return img


WHALE = ['d0dbe0', 'd8e2e6', 'e0e9ec', 'c6d2d8']


def hushwhale():
    b = Boxes(256, 128, 31)
    mottle = smooth_noise(8, 256, 128, 16)

    def hide(i, j, w, h):
        return rgb(b.r.choice(WHALE[:3]) if b.r.random() < 0.9 else WHALE[3])

    def back(i, j, w, h):
        # Old pale scars, and the grey of its back.
        return rgb('edf3f5') if mottle(i * 3 + h, j * 2 + w) > 0.78 else rgb(b.r.choice(['bccad1', 'c4d1d7', 'b3c2ca']))

    def belly(i, j, w, h):
        return rgb(b.r.choice(['e9eff1', 'f1f5f6', 'dfe8eb']))

    def grooves(i, j, w, h):
        return rgb('a9bac2') if i % 3 == 1 else belly(i, j, w, h)

    def flank(i, j, w, h):
        if j < 3 + mottle(i * 2, 40) * 4:
            return back(i, j, w, h)
        return belly(i, j, w, h) if j > h - 5 - mottle(i * 3, 80) * 3 else hide(i, j, w, h)

    def cheek(left):
        def paint(i, j, w, h):
            # The eye sits low and far back, half shut.
            x = i if left else w - 1 - i
            if 19 <= x <= 21 and 7 <= j <= 9:
                return rgb('8fa3ad' if j == 7 else '10171c' if x == 20 or j == 8 else '51636d')
            return back(i, j, w, h) if j < 3 else hide(i, j, w, h)
        return paint

    b.box(0, 0, 24, 18, 28, hide, top=back, bottom=grooves, left=flank, right=flank)
    b.box(0, 46, 22, 11, 25, hide, top=back, bottom=lambda *a: rgb('7f939d'), left=cheek(True), right=cheek(False))
    b.box(0, 82, 21, 6, 25, lambda i, j, w, h: rgb('a9bac2') if j % 3 == 2 else belly(i, j, w, h), bottom=grooves, top=lambda *a: rgb('7f939d'))
    b.box(104, 0, 18, 13, 20, hide, top=back, bottom=belly, left=flank, right=flank)
    b.box(180, 0, 2, 4, 9, back)
    b.box(104, 34, 10, 7, 17, hide, top=back, bottom=belly)
    b.box(104, 60, 34, 2, 11, lambda i, j, w, h: rgb('e6eef0') if j > h - 3 and h > 4 else back(i, j, w, h))
    b.box(104, 76, 20, 2, 10, lambda i, j, w, h: rgb('e6eef0') if h > 4 and j > h - 3 else back(i, j, w, h), bottom=belly)
    # The blowhole.
    for x, y in [(25 + 9, 46 + 17), (25 + 12, 46 + 17), (25 + 9, 46 + 18), (25 + 12, 46 + 18)]:
        b.img.putpixel((x, y), rgb('5c707a'))
    return b.img


def hushwhale_lights():
    img, r = new(256, 128), random.Random(17)

    def scatter(x, y, w, h, n, spine):
        for _ in range(n):
            # Gathered along the middle of the back, as if they had settled there.
            px = x + int(min(w - 1, max(0, r.gauss(w / 2, w / 5) if spine else r.random() * w)))
            py = y + r.randrange(h)
            img.putpixel((px, py), rgb(r.choice(['5fa9b5', '7fc4cc', '3f7f8f', 'a9e2e4'])))

    scatter(28, 0, 24, 28, 58, True)
    scatter(25, 46, 22, 25, 40, True)
    scatter(124, 0, 18, 20, 34, True)
    scatter(121, 34, 10, 17, 16, True)
    scatter(115, 60, 34, 11, 14, False)
    for x in (0, 52):
        scatter(x, 28, 28, 7, 12, False)
    return img


# ---- The ship. Grey where it is tinted by the wood or the wool she is built of; 16 pixels to a block.
# Painted in seven flat tones, from ink to glint. Shadows lean to purple and lights to yellow.
TIMBER = [(54, 40, 52), (118, 96, 104), (162, 142, 140), (200, 184, 172), (228, 216, 198), (247, 239, 218), (255, 253, 232)]
CLOTH = [(74, 62, 78), (142, 126, 138), (190, 176, 178), (221, 210, 204), (240, 232, 222), (251, 246, 236), (255, 253, 246)]


class Painting:
    """Tones from 0 to 6, laid on roughly and only then turned into flat colours, so that edges between them break up into clumps."""

    def __init__(self, w, h, tone, seed):
        self.w, self.h, self.r = w, h, random.Random(seed)
        self.at = [[float(tone)] * w for _ in range(h)]
        self.ink = {}

    def add(self, x, y, by):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.at[y][x] += by

    def line(self, x, y, tone):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.ink[x, y] = tone

    def rough(self, by, wide=3, high=1):
        """Brush marks: clumps a few pixels long."""
        for y in range(0, self.h, high):
            x = -self.r.randint(0, wide)
            while x < self.w:
                n = self.r.randint(1, wide * 2)
                d = self.r.choice([-1, -.5, 0, 0, .5, 1]) * by
                for a in range(n):
                    for b in range(high):
                        self.add(x + a, y + b, d)
                x += n

    def glow(self, cx, cy, rx, ry, by):
        for y in range(self.h):
            for x in range(self.w):
                d = math.hypot((x - cx) / rx, (y - cy) / ry)
                if d < 1:
                    self.at[y][x] += by * (1 - d)

    def onto(self, img, x0, y0, tones=TIMBER):
        for y in range(self.h):
            for x in range(self.w):
                t = self.ink.get((x, y), self.at[y][x])
                img.putpixel((x0 + x, y0 + y), tones[max(0, min(6, int(math.floor(t + .5))))] + (255,))


def boards(p, high, joint, nails=True, creases=(), top=0, seam=0):
    """Broad boards along x: light along the upper edge, dark along the lower one, ink in the seam."""
    for b in range(top, p.h, high):
        x, lift = -p.r.randint(0, joint[0]), 0
        while x < p.w:
            n = p.r.randint(*joint)
            lift = p.r.choice([t for t in (-.55, -.2, .15, .5) if t != lift])
            for a in range(x, x + n):
                for k in range(high):
                    p.add(a, b + k, lift + (1.05 if k == 0 else -.75 if k == high - 2 else 0))
                p.line(a, b + high - 1, seam)
            if n > 6:
                for k in range(high - 1):
                    p.line(x + n - 1, b + k, 1)
                    p.add(x + n, b + k, .7)
                if nails:
                    k = high // 2 - 1
                    for a in (x + 2, x + n - 4):
                        p.line(a, b + k, 1)
                        p.add(a, b + k + 1, .9)
                # A knot or a scratch
                a, k = x + p.r.randint(5, max(6, n - 6)), p.r.randint(1, high - 3)
                if p.r.random() < .45:
                    for d in range(p.r.randint(3, 7)):
                        p.add(a + d, b + k, -1.3)
                        p.add(a + d + 1, b + k + 1, .6)
            x += n
    for c in creases:
        for y in range(p.h):
            p.line(c, y, 1 if (y + c) % 7 else 0)
            p.add(c - 1, y, -.6)
            p.add(c + 1, y, 1)


def ship_sheet():
    img = new(256, 256)
    creases = (28, 102, 144)
    # Down her side: bulwark, side, bottom
    for y, tone, seed, high in ((0, 4.3, 1, 8), (16, 4.1, 2, 8), (32, 3.7, 3, 8)):
        p = Painting(176, 16, tone, seed)
        p.rough(.55, 4)
        p.glow(66, 5, 50, 18, 1.5)
        p.glow(160, 4, 30, 18, 1.3)
        p.glow(6, 14, 26, 18, -1.4)
        p.glow(110, 13, 32, 15, -1.3)
        boards(p, high, (30, 54), creases=creases)
        if y == 32:
            for x in range(176):
                for k in range(p.r.choice([1, 2, 2, 3])):
                    p.add(x, k, -1.2)
        p.onto(img, 0, y)
    # Trim: one thick timber
    p = Painting(176, 8, 3.9, 4)
    p.rough(.6, 5)
    for x in range(176):
        p.add(x, 0, 1.5)
        p.add(x, 1, .5)
        p.add(x, 6, -.7)
        p.line(x, 7, 1)
    x = 9
    while x < 176:
        p.line(x, 3, 1)
        p.add(x, 4, 1)
        for d in range(p.r.randint(3, 8)):
            p.add(x + 5 + d, 4 + d // 5, -1.2)
        x += p.r.randint(17, 27)
    p.onto(img, 0, 48)
    # Spars: lit down the middle, darker at both edges, with rope bound round them
    p = Painting(176, 8, 3.8, 5)
    p.rough(.6, 6)
    for x in range(176):
        for y, by in enumerate((-.8, .5, 1.2, .8, .1, -.4, -1.1, -1.6)):
            p.add(x, y, by)
        if x % 44 in (30, 31, 32):
            for y in range(8):
                p.line(x, y, (5, 4, 2)[x % 44 - 30] if y < 5 else 1)
        if x % 44 in (29, 33):
            for y in range(8):
                p.line(x, y, 0)
    p.onto(img, 0, 56)
    # Deck
    p = Painting(176, 56, 4.2, 6)
    p.rough(.45, 5)
    for cx, cy, rx, ry, by in ((66, 28, 70, 30, .9), (150, 28, 30, 18, .6), (96, 28, 11, 11, -1.4), (28, 28, 9, 11, -1.1), (66, 1, 100, 9, -1.2), (66, 55, 100, 9, -1.2)):
        p.glow(cx, cy, rx, ry, by)
    boards(p, 7, (26, 46), top=0, seam=1)
    p.onto(img, 0, 64)
    # Her stern, wider at the top; the name goes on the upper boards
    p = Painting(48, 41, 4, 7)
    p.rough(.45, 4)
    p.glow(24, 8, 26, 14, .9)
    for top, high in ((0, 15), (15, 13), (28, 13)):
        for x in range(48):
            p.add(x, top, 1.2)
            p.line(x, top + high - 1, 0)
            if top:
                p.line(x, top + high // 2, 1)
                p.add(x, top + high // 2 + 1, .9)
            if top == 28:
                for k in range(high):
                    p.add(x, top + k, -.6)
    p.onto(img, 198, 96)
    # Canvas: cloths sewn side by side, patches where the ropes pull, folds running out from them
    for x0, kind in ((0, 0), (96, 1)):
        p = Painting(90, 90, 4.6, 20 + kind)
        p.rough(.4, 5, 2)
        p.glow(40, 40, 44, 48, 1.3)
        p.glow(88, 90, 66, 40, -1.6)
        p.glow(0, 60, 20, 66, -1.8)
        for c in (30, 60):
            for a in range(90):
                x, y = (c, a) if kind == 0 else (a, c)
                p.line(x, y, 2 if a % 5 else 3)
                p.add(x + (kind == 0), y + (kind == 1), 1)
                p.add(x - (kind == 0), y - (kind == 1), -.7)
        corners = ((0, 89, 1, -1), (89, 89, -1, -1), (89, 0, -1, 1), (0, 0, 1, 1)) if kind == 0 else ((0, 89, 1, -1), (89, 89, -1, -1), (44, 0, 1, 1))
        for cx, cy, sx, sy in corners:
            for slope, long in ((.35, 34), (.9, 26), (2.1, 30)):
                for a in range(8, long):
                    n = math.hypot(1, slope)
                    x, y = int(cx + sx * a / n), int(cy + sy * a * slope / n)
                    p.add(x, y, -1.3 if a < long * .7 else -.7)
                    p.add(x, y + 1, .5)
            for a in range(13):
                for b in range(13 - a):
                    p.add(cx + sx * a, cy + sy * b, -.7)
                p.line(cx + sx * a, cy + sy * (12 - a), 1)
        if kind == 0:
            for x in range(4, 90, 9):
                for d in range(6):
                    p.line(x, 62 + d, 0 if d in (0, 5) else 1)
            for x in range(90):
                p.add(x, 61, -1.1)
                p.add(x, 62, .6)
            # Somebody has mended it
            for x in range(66, 78):
                for y in range(20, 31):
                    p.add(x, y, -.9)
                    if x in (66, 77) or y in (20, 30):
                        p.line(x, y, 1 if (x + y) % 2 else 3)
        for a in range(90):
            for x, y in ((a, 0), (a, 89), (0, a), (89, a)):
                p.line(x, y, 1)
        p.onto(img, x0, 128, CLOTH)
    # The same canvas, gathered and tied
    p = Painting(176, 12, 4.2, 30)
    p.rough(.7, 4)
    for x in range(176):
        for y in range(12):
            p.add(x, y, (.9 if y < 3 else -.9 if y > 8 else 0) - (1.2 if (x + y * 3) % 17 < 3 else 0))
            if x % 18 in (8, 9, 10):
                p.line(x, y, 0 if x % 18 != 9 else 2)
    p.onto(img, 0, 224, CLOTH)
    p = Painting(176, 2, 4, 31)
    for x in range(176):
        p.add(x, 0, .8 if x % 4 < 2 else -1)
        p.add(x, 1, -1.4 if x % 4 < 2 else -.4)
    p.onto(img, 0, 236)
    # Hatch covers: a grating over a hold, boards over none
    p = Painting(20, 18, 4.3, 32)
    p.rough(.4, 3)
    for x in range(20):
        for y in range(18):
            if x % 5 in (2, 3, 4) and y % 5 in (2, 3, 4) and x > 1 and y > 1:
                p.line(x, y, 0)
            elif y % 5 == 0 or x % 5 == 0:
                p.add(x, y, 1)
    p.onto(img, 180, 0)
    p = Painting(20, 18, 4, 33)
    p.rough(.5, 4)
    boards(p, 6, (40, 50))
    p.onto(img, 180, 24)
    # Lantern
    glass = ['oooooo', 'oyywyo', 'oywwyo', 'oywwao', 'oayyao', 'oooooo']
    for y, row in enumerate(glass):
        for x, c in enumerate(row):
            img.putpixel((208 + x, y), rgb({'o': '2a241f', 'y': 'ffd768', 'w': 'fff6c8', 'a': 'f0a13c'}[c]))
    # Plain white, for the outline
    for x in range(4):
        for y in range(4):
            img.putpixel((216 + x, y), (255, 255, 255, 255))
    # Pennant
    p = Painting(30, 9, 4.6, 34)
    p.rough(.5, 4)
    for x in range(30):
        p.add(x, 1, .8)
        p.add(x, 7, -1.4)
        p.line(x, 0, 1)
        p.line(x, 8, 1)
        if x > 27:
            for y in range(9):
                p.line(x, y, 1)
    p.onto(img, 208, 12, CLOTH)
    # Cut ends of timbers
    p = Painting(8, 8, 4.4, 35)
    for x in range(8):
        for y in range(8):
            if max(abs(x - 3.5), abs(y - 3.5)) in (1.5, 3.5):
                p.add(x, y, -1.6)
    p.onto(img, 208, 24)
    return img


def keel_icon():
    return art([
        '................',
        '................',
        '.............dd.',
        '............dmd.',
        '.dd........dmld.',
        '.dmd..d..d.dmd..',
        '..dmddmddmdmd...',
        '..dlmdmddmdmd...',
        '...dlmdmdmdmd...',
        '...dllmmmmmld...',
        '....dllllllmd...',
        '.....dddddddd...',
        '................',
        '................',
        '................',
        '................'], {'d': '4e3a22', 'm': '86673c', 'l': 'b08c57'})


def bottled_ship_icon():
    return art([
        '................',
        '................',
        '........r.......',
        '...gggggmgggg...',
        '..gwwwwsmwwwwg..',
        '.gw...ssm...wgcc',
        '.gw..sssms..wgcC',
        '.gw.ssssmss.wgcC',
        '.gw...bbbbb.wgcc',
        '.gaaaabbbbaaag..',
        '..gaAaaAaaAag...',
        '...ggggggggg....',
        '................',
        '................',
        '................',
        '................'], {'g': '8fb6bd', 'w': (222, 240, 242, 120), 's': 'f4ead2', 'm': '6b4a2a', 'b': '9a6c3d', 'a': '2f6f9e', 'A': '5b9cc4', 'c': 'a67c4b', 'C': '7d5a33', 'r': 'b7443a', '.': (200, 228, 232, 0)})


def pipe_icon():
    return art([
        '................',
        '................',
        '................',
        '..........oo....',
        '.........osho...',
        '........osho....',
        '.......osho.....',
        '......osso......',
        '.oooooosso......',
        'ohhsssssoo......',
        'osddsssoshho....',
        '.oooooosdsso....',
        '......osddso....',
        '.......oooo.....',
        '................',
        '................'], {'o': '4a5158', 's': 'aeb8bf', 'h': 'e6edf0', 'd': '7c878f'})


def main():
    for name, img in {
        'block/driftwood': driftwood_side(), 'block/driftwood_top': driftwood_top(), 'block/driftwood_planks': driftwood_planks(), 'block/sea_glass': sea_glass(),
        'block/moonbell_open': moonbell(True), 'block/moonbell_closed': moonbell(False), 'block/diving_bell_side': bell_side(), 'block/diving_bell_top': bell_top(),
        'block/diving_bell_glow': bell_glow(), 'block/bell_rope': rope(), 'block/bell_float': bell_float(), 'item/message_in_a_bottle': message_bottle(),
        'item/diving_bell': bell_icon(), 'item/heart_compass_still': compass(None), 'map/decorations/island': island_mark(),
        'block/crate': crate_plain(), 'block/cargo': crate_cargo(), 'block/fresh_cargo': crate_fresh(), 'block/sealed_cargo': crate_sealed(), 'block/lighthouse_lamp': lighthouse_lamp(),
        'entity/lighthouse_beam': lighthouse_beam(), 'entity/lighthouse_glow': lighthouse_glow(), 'entity/harbormaster': harbormaster(), 'item/harbor_chart': harbor_chart(), 'item/harbormaster_spawn_egg': harbormaster_egg(),
        'map/decorations/harbor': harbor_mark(),
        'block/cold_lantern': cold_lantern(), 'item/black_bottle': black_bottle(), 'item/divers_helmet': helmet_icon(), 'item/cold_lure': lure_icon(), 'item/conch': conch(),
        'item/lanternjaw_spawn_egg': spawn_egg(), 'entity/lanternjaw': lanternjaw(), 'entity/lanternjaw_lure': lanternjaw_lure(), 'entity/lanternjaw_eyes': lanternjaw_eyes(),
        'entity/equipment/humanoid/divers': helmet_worn(), 'mob_effect/following_sea': effect_icon(), 'map/decorations/trench': trench_mark(),
        'item/storm_pearl': storm_pearl(), 'mob_effect/stillness': stillness_icon(), 'entity/great_wave': great_wave(), 'entity/great_wave_foam': great_wave_foam(),
        'entity/ship': ship_sheet(), 'item/keel': keel_icon(), 'item/ship_in_a_bottle': bottled_ship_icon(), 'item/bosuns_pipe': pipe_icon(),
        'entity/hushwhale': hushwhale(), 'entity/hushwhale_lights': hushwhale_lights(),
    }.items():
        save(img, name)
    # Only the petals, drawn a second time at full brightness.
    petals = moonbell(True)
    for x in range(16):
        for y in range(16):
            if petals.getpixel((x, y))[:3] in [rgb(c)[:3] for c in STEM.values()]:
                petals.putpixel((x, y), (0, 0, 0, 0))
    save(petals, 'block/moonbell_glow')
    for i in range(32):
        save(compass(i), f'item/heart_compass_{i:02}')
    for i in range(3):
        save(current(i), f'particle/current_{i}')
        save(spray(i), f'particle/spray_{i}')
    for i in range(4):
        save(storm_glass(i), f'item/storm_glass_{i}')
        save(gull(i), f'particle/gull_{i}')


main()
