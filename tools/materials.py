"""Native 64 px artwork. Each veneer is a continuous six-block torus."""
from dataclasses import dataclass
from math import tau

import numpy as np
from PIL import Image

WOODS = ("walnut", "mahogany", "oak")
N = 6 * 64


def rgb(a):
    return Image.fromarray(np.clip(np.rint(a), 0, 255).astype("uint8"))


def veneer(wood):
    """Quarter-cut ribbon, open-pore oak and figured walnut have distinct grain."""
    seeds = {"walnut": 517, "mahogany": 86, "oak": 163}
    rng = np.random.default_rng(seeds[wood])
    y, x = np.mgrid[:N, :N] * (tau / N)

    def noise(cols, rows):
        # Bicubic-size variation without non-periodic edges. Cubic smoothstep
        # makes both first derivatives vanish where a noise cell starts.
        a = rng.standard_normal((rows, cols))
        q, p = x * (cols / tau), y * (rows / tau)
        i, j = q.astype(int) % cols, p.astype(int) % rows
        u, v = q % 1, p % 1
        u, v = u*u*(3-2*u), v*v*(3-2*v)
        k, l = (i+1) % cols, (j+1) % rows
        return ((1-u) * a[j, i] + u * a[j, k]) * (1-v) + ((1-u)*a[l, i] + u*a[l, k])*v

    # Grain follows each cut through the growth rings. The coordinates wrap
    # before cutting into 36 tiles, including at negative world positions.
    warp = .095*noise(4, 4) + .018*noise(7, 13) + .006*noise(22, 22)
    t = y + .085*np.sin(x+2*y) + warp
    ribbon = np.sin(13*t + 1.2*np.sin(3*x+2*y))
    fine = 3.7*noise(60, N) + 3.2*noise(15, 254) + 3.6*noise(N, N)
    pores = np.maximum(0, noise(122, N)-1.04)
    if wood == "walnut":
        base = (112, 65, 40)
        heart = np.sqrt(.04 + (1-np.cos(4*t+.56*np.sin(2*x))) + .63*(1-np.cos(2*x+y)))
        ring = 53*heart + 1.2*noise(3, 8)
        curl = np.sin(ring + .25*np.sin(ring*2))
        value = (11*np.cos(4*t+x) + 6*noise(4, 10) + 5*ribbon + 6*curl
                 - 12*np.maximum(0, curl)**6 + 3*np.sin(2.2*ring)
                 + 5*np.sin(7*heart) + fine - 13*pores)
    elif wood == "mahogany":
        base = (133, 53, 34)
        grain = y + .36*warp + .054*np.sin(2*x+y)
        stripe = 21*grain + .7*np.sin(4*x+2*y)
        sheen = np.sin(8*grain+2*np.cos(x-y)) * np.sin(2*x+.7*np.sin(y))
        value = (9*np.sin(6*grain) + 10*sheen + 7*np.sin(stripe)
                 + 4*np.sin(49*grain+np.sin(8*grain)) + 3*noise(5, 82)
                 + fine - 15*pores)
    else:
        base = (177, 119, 65)
        ring = 32*(y + .67*warp + .16*np.cos(2*x+y)) + 2*np.sin(7*t)
        early = np.maximum(0, np.sin(ring))
        rays = np.maximum(0, noise(38, 208)-1.4)
        value = (10*np.cos(5*t) + 6*noise(4, 13) - 16*early**5
                 + 5*np.sin(2*ring) + 17*rays + fine - (12 + 30*early)*pores)
    return rgb(base + value[:, :, None] * (1.04, .87, .61))


@dataclass(frozen=True)
class Binding:
    name: str
    color: str
    width: int
    height: int
    depth: int
    ribs: tuple
    label: str
    stamp: str


# One texel is 1/64 of a block. Each entry is an authored binding, not a tint.
BOOKS = (
    Binding("Oxblood",  "932d28", 6, 25, 20, (2, 9, 19, 22), "351e18", "lozenge"),
    Binding("Malachite","275246", 5, 22, 17, (1, 4, 12, 19), "792c1a", "bud"),
    Binding("Saddle",   "a85b29", 7, 24, 19, (2, 10, 17, 21), "42221b", "star"),
    Binding("Indigo",   "293c63", 6, 26, 21, (1, 3, 12, 22, 24), "762621", "fleuron"),
    Binding("Umber",    "61311d", 4, 19, 16, (2, 8, 16), "974727", "dots"),
    Binding("Honey",    "c28643", 5, 21, 16, (2, 11, 18), "583723", "lozenge"),
    Binding("Cordovan", "59202b", 8, 25, 20, (1, 4, 11, 19, 22), "27221e", "star"),
    Binding("Peacock",  "1e545e", 6, 23, 19, (1, 9, 18, 21), "342122", "bud"),
    Binding("Olive",    "626034", 5, 24, 18, (2, 10, 20, 22), "66301d", "fleuron"),
    Binding("Ebony",    "352e2a", 7, 26, 22, (1, 4, 13, 21, 24), "873320", "lozenge"),
    Binding("Russet",   "aa442a", 4, 22, 15, (2, 5, 12, 19), "4f231a", "dots"),
    Binding("Aubergine","623147", 6, 20, 16, (1, 8, 17), "362232", "star"),
)
STAMPS = {
    "lozenge": (".#.", "#.#", ".#."),
    "bud":     ("#.#", ".#.", ".#."),
    "star":    (".#.", "###", ".#."),
    "fleuron": ("#.#", ".#.", "#.#"),
    "dots":    ("##", "..", "##"),
}


def leather(index):
    """Spine at (0,0), tooled cover at (16,0) and page head at (0,32)."""
    b = BOOKS[index]
    w, h, d = b.width, b.height, b.depth
    rng = np.random.default_rng(8000+index)
    pigment = np.array(tuple(bytes.fromhex(b.color)), dtype=float)
    leather = np.full((64, 64, 3), pigment) + rng.normal(0, 5.5, (64, 64, 1))
    gold = np.array([241., 188., 98.]) if index % 3 != 1 else np.array([219., 168., 86.])
    spine = leather[:h, :w]
    # Rounded binding with a dark joint at each edge and off-centre reflection.
    u = np.linspace(0, 1, w)
    roll = .53 + .65*np.sin(u*np.pi)**.56 - .18*u
    spine *= roll[None, :, None]
    spine[:, 1] += (27, 18, 12)
    spine[0] += 24
    spine[-1] *= .6
    first = next(r for r in b.ribs if r >= 8)
    start = max(r for r in b.ribs if r < first) + 1
    spine[start:first, 1:-1] = tuple(bytes.fromhex(b.label))
    for row in (start+1, first-2):
        spine[row, 1:-1] = gold * rng.uniform(.62, 1.06, (w-2, 1))
    if first-start >= 6:
        spine[first-3, w//2-1:w//2+1] = gold*.78
    for n, r in enumerate(b.ribs):
        spine[r+1] *= .56
        spine[r] *= 1.24
        if (n+index) % 4 != 3 or w > 5:
            spine[r, 1:-1] = gold * roll[1:-1, None] * rng.uniform(.82, 1.02)
    stamp = STAMPS[b.stamp]
    top = (first + b.ribs[b.ribs.index(first)+1]) // 2 - 1
    for j, line in enumerate(stamp):
        for k, ch in enumerate(line):
            if ch == "#":
                spine[top+j, (w-len(line))//2+k] = gold*rng.uniform(.72, 1.05)
    # Board, hinge and double ruled border.
    cover = leather[:h, 16:16+d]
    cover[:, 1] *= .52
    cover[:, 2] += (20, 15, 8)
    cover[[0, -1]] *= .67
    cover[:, -1] *= .67
    cover[[2, -3], 3:-2] = gold*.7
    cover[2:-2, [3, -3]] = gold*.7
    cover[h//2-2:h//2+3, d//2] = gold*.8
    cover[h//2, d//2-2:d//2+3] = gold*.8
    # Visible ends of the leaves, framed by a slightly overhanging cover.
    pages = leather[32:32+d, :w]
    pages[1:-1, 1:-1] = (201, 165, 112) + rng.normal(0, 14, (1, w-2, 1))
    pages[1, 1:-1] *= .70
    pages[-2, 1:-1] *= .77
    # Padding limits bleed when the atlas builds lower mip levels.
    for x, y, a, c in ((0, 0, w, h), (16, 0, d, h), (0, 32, w, d)):
        leather[y:y+c, x+a:x+a+4] = leather[y:y+c, x+a-1:x+a]
        leather[y+c:y+c+4, x:x+a+4] = leather[y+c-1:y+c, x:x+a+4]
    return rgb(leather)
