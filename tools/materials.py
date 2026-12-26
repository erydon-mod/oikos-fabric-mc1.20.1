"""Native 64 px artwork. Each veneer is a continuous six-block torus."""
from dataclasses import dataclass, replace
from math import tau

import numpy as np
from PIL import Image

WOODS = ("walnut", "oak")
N = 6 * 64
GOLD_LEAF = (229, 160, 29)  # ERYDON bronze albedo, #e5a01d
# Match ERYDON's cover_bronze_gloss_s. LabPBR green 255 takes the metal
# tint from albedo, so brass and both leaf colours keep their own hue.
POLISHED_METAL = (255, 255, 0, 255)


def rgb(a):
    return Image.fromarray(np.clip(np.rint(a), 0, 255).astype("uint8"))


def brass():
    """Match the flat cabinet brass. Only the grip normal rounds its edges."""
    normal = np.full((64, 64, 4), (128, 128, 255, 255), dtype=float)
    normal[:, 0, 0] = 93
    normal[:, 1, 0] = 163
    return {"": Image.new("RGB", (64, 64), GOLD_LEAF),
            "_s": Image.new("RGBA", (64, 64), POLISHED_METAL),
            "_n": rgb(normal)}


def gilt():
    """The thronos and leather bindings use the same gold leaf."""
    return {"": Image.new("RGB", (64, 64), GOLD_LEAF),
            "_s": Image.new("RGBA", (64, 64), POLISHED_METAL),
            "_n": Image.new("RGBA", (64, 64), (128, 128, 255, 255))}


def veneer(wood):
    """Open-pore oak and figured walnut have distinct grain."""
    seeds = {"walnut": 517, "oak": 163}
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
        base = (61, 36, 23)
        heart = np.sqrt(.04 + (1-np.cos(4*t+.56*np.sin(2*x))) + .63*(1-np.cos(2*x+y)))
        ring = 53*heart + 1.2*noise(3, 8)
        curl = np.sin(ring + .25*np.sin(ring*2))
        value = (11*np.cos(4*t+x) + 6*noise(4, 10) + 5*ribbon + 6*curl
                 - 12*np.maximum(0, curl)**6 + 3*np.sin(2.2*ring)
                 + 5*np.sin(7*heart) + fine - 13*pores)
    else:
        base = (177, 119, 65)
        ring = 32*(y + .67*warp + .16*np.cos(2*x+y)) + 2*np.sin(7*t)
        early = np.maximum(0, np.sin(ring))
        rays = np.maximum(0, noise(38, 208)-1.4)
        value = (10*np.cos(5*t) + 6*noise(4, 13) - 16*early**5
                 + 5*np.sin(2*ring) + 17*rays + fine - (12 + 30*early)*pores)
    contrast = {"walnut": .65, "oak": 1.0}[wood]
    diffuse = rgb(base + contrast * value[:, :, None] * (1.04, .87, .61))
    # Compute the relief on the uncut torus so that neighbouring tiles share
    # their derivatives, including at the 6x6 repeat boundary.
    spec = np.full((N, N, 4), (198, 10, 4, 255), dtype=float)
    spec[:, :, 0] = np.clip(198 + .32*value - 5*pores, 166, 217)
    normal = np.full((N, N, 4), (128, 128, 255, 255), dtype=float)
    for channel, axis in enumerate((1, 0)):
        slope = np.roll(value, 1, axis=axis)-np.roll(value, -1, axis=axis)
        normal[:, :, channel] += np.clip(.11*slope, -6, 6)
    return {"": diffuse, "_s": rgb(spec), "_n": rgb(normal)}


@dataclass(frozen=True)
class Binding:
    name: str
    color: str
    width: int
    height: int
    depth: int
    ribs: tuple
    # Tuples of (y, pixel pattern). Each pattern is centred on the spine.
    # # is gold leaf, + is a blind stamp, ! a light inlay, * a dark onlay,
    # r dyed red leather, and . leaves the grain exposed.
    ornaments: tuple
    device: str


# Each spine is drawn on the native texel grid. Companion volumes share
# dimensions so that runs of related books sit together like bound sets.
BOOKS = (
    Binding("Oxblood", "632e27", 6, 25, 20, (2, 10, 19, 22), (
        (4, "****/*##*/****/####/****/**#*"),
        (13, ".#./.#./.#."),
        (19, "####/..../..../++++"),
    ), "..#../.###./##.##/.###./..#.."),
    Binding("Tobacco", "725039", 5, 24, 17, (1, 21), (
        (2, ".#./#.#/.#./.+./++./.+./.++/.+./++./.+./.++/.+./++./.+./.++/.+./.#."),
        (20, "###"),
    ), "..#../.#.#./..#../###../..###/.##../..#.."),
    Binding("Saddle", "9a6845", 7, 24, 19, (3, 18, 21), (
        (0, "*******/*******/+++++++"),
        (5, "+++++/+!!!+/+***+/+!!!+/+*!*+/+!!!+/+++++"),
        (14, "+.+.+/.#+#./..#.."),
        (20, "*******/++...++/*******/*******"),
    ), "..#../.#.#./#...#/#####/#...#/#...#"),
    Binding("Espresso", "392b26", 6, 26, 21, (23,), (
        (1, "+..+/...."),
        (4, "..##/.##./.##./..##"),
        (10, "+.../...+/..../.#../###./.#../..../...+/+..."),
        (22, "++++"),
        (24, ".##."),
    ), "#.....#/...#.../...#.../.#####./...#.../...#.../#.....#"),
    Binding("Umber", "563c2c", 4, 17, 16, (2, 5, 11, 14), (
        (6, "rr/rr/##/rr/rr"),
        (13, "++"),
    ), "#...#/.#.#./..#../.#.#./#...#"),
    Binding("Buff", "ae8962", 5, 23, 16, (1, 12, 20), (
        (2, "rrrrr/r###r/rrrrr/r#r#r/rrrrr/rrrrr"),
        (9, "+.+/.+./+.+"),
        (16, "..*/.*./*.."),
        (20, "rrrrr"),
    ), "#...#/#...#/#...#/.#.#./..#.."),
    Binding("Cordovan", "502e25", 8, 25, 20, (2, 8, 17, 20), (
        (1, "######"),
        (3, "+....+/.+..+./..++.."),
        (9, "..##../.#..#./#.##.#/#.##.#/.#..#./..##.."),
        (16, "..++../.+..+./+....+"),
        (20, "++++++/....../.####."),
    ), "#..#..#/.#####./......./.#####./.##.##./.#...#./.##.##./..###../...#..."),
    Binding("Chestnut", "78422e", 6, 21, 19, (), (
        (1, "+..+/+..+/++++/+..+/+..+/.++./.++./.++./.##./.##./.++./.++./.++./.++./+..+/+..+/++++/+..+"),
    ), "#..#..#/.#.#.#./..###../...#.../..###../.#.#.#./#..#..#"),
    Binding("Fawn", "897055", 5, 20, 18, (2, 16), (
        (1, "###"),
        (4, ".+./+.+/.+./+.+/.+./+.+/.+."),
        (12, "***/!*!/!!!/***"),
        (18, ".#."),
    ), "..#../.#.#./#...#/.#.#./..#.."),
    Binding("Ebony", "292420", 7, 26, 22, (1, 7, 18, 24), (
        (1, "+++++/...../+.+.+/+.+.+/.+.+./..+.."),
        (8, "rrrrr/r###r/rrrrr/r#r#r/rrrrr"),
        (14, "..#../.###./#.#.#/..#.."),
        (19, "+++++/+...+/+.#.+/+...+/+++++"),
    ), "#.#.#/#.#.#/#.#.#/#.#.#/#.#.#"),
    Binding("Russet", "884f36", 4, 22, 15, (3, 17), (
        (0, "****/****/****"),
        (5, "+./.+/../+./../.+/../+./../.+/../+."),
        (18, "****/*##*/****/****"),
    ), ".#.#./#...#/.#.#./..#../.#.#./#...#/.#.#."),
    Binding("Claret", "58302c", 6, 18, 16, (7, 14), (
        (1, "+..+/.++./+..+/.++./+..+"),
        (8, "****/####/****/*##*/****"),
        (15, ".++./+..+"),
    ), "##.##/#.#.#/.#.#./#.#.#/##.##"),
)


# Each companion shares a texture sheet with the original. The first pair
# has matching labels and carries the volume numbers I and II.
COMPANIONS = (
    ("582922", (2, 10, 19, 22), ((4, "****/*##*/****/####/****/**#*"),
                               (13, "#.#/#.#/#.#"), (19, "####/..../..../++++")),
     "#####/..#../..#../..#../#####"),
    ("5f4734", (3, 13, 19), ((4, "***/###/***/#.#/***/***"),
                              (16, "+.+/.+./+.+")), "##.##/.#.#./..#../.#.#./##.##"),
    ("85573a", (3, 20), ((1, ".+++."), (6, "+...+/...../..+../...../+...+"),
                          (14, "*****/***#*/*****/**##*/*****")), "...#.../..#.#../.#...#./#..#..#/.#...#./..#.#../...#..."),
    ("42302b", (1, 8, 18, 24), ((2, "rrrr/r##r/rrrr/####/r##r/rrrr"),
                                (10, "++++/+..+/+..+/++++"), (20, "++++")), "####./#...#/#..../#...#/.###."),
    ("664c39", (1, 9, 15), ((2, "++"), (5, ".!/!./.!"),
                            (11, "**/##/**")), "..#../..#../#####/..#../..#.."),
    ("997954", (5, 14, 17), ((1, "***/+++/***"), (7, ".*./*.*/*.*/.*."),
                              (16, "###"), (19, "r.r/.r.")), ".###./#...#/#...#/#...#/.###."),
    ("432820", (3, 9, 17, 22), ((1, ".++++."), (4, "******/#*#*#*/#*#*#*/#*#*#*/******"),
                                (11, "..++../.+..+./+....+/.+..+./..++.."), (19, "++++++")),
     "#######/#.....#/#.#.#.#/#.....#/#######"),
    ("693a2b", (2, 11, 16), ((3, "****/*##*/****/*##*/****/*#**/****"),
                              (13, "+..+"), (18, ".++.")), "..#../..#../#####/.#.#./#...#"),
    ("77604b", (5, 15), ((1, ".#./###/.#."), (7, "rrr/r!!/rrr/r!r/rrr"),
                          (17, "+++")), "#####/#..#./..#../.#..#/#####"),
    ("272322", (2, 11, 21), ((3, "+...+/.+.+./..#../.+.+./+...+"),
                              (13, "!!!!!/!***!/!!!!!/!!*!!/!!!!!"), (23, ".###.")),
     "#.....#/.#...#./..#.#../...#.../..#.#../.#...#./#.....#"),
    ("704231", (4, 8, 15, 18), ((1, "##"), (9, "**/!!/**/!!/**"), (19, "++")),
     "#####/#...#/#####/#..../#...."),
    ("462b29", (1, 10, 15), ((3, "++++/++.+/+.++/++.+/++++"),
                              (12, "#..#/.##.")), "...#.../.#####./#..#..#/.#####./...#..."),
)


def pattern(rows):
    lines = rows.split("/")
    assert len({len(line) for line in lines}) == 1
    return np.array([list(line) for line in lines])


def paint_binding(index, alternate):
    b = BOOKS[index]
    if alternate:
        color, ribs, ornaments, motif = COMPANIONS[index]
        b = replace(b, color=color, ribs=ribs, ornaments=ornaments, device=motif)
    w, h, d = b.width, b.height, b.depth
    rng = np.random.default_rng(8000+index+100*alternate)
    pigment = np.array(tuple(bytes.fromhex(b.color)), dtype=float)
    grain = rng.normal(0, 1, (64, 64))
    diffuse = pigment + 5.5*grain[:, :, None]
    spec = np.full((64, 64, 4), (113, 9, 14, 255), dtype=float)
    spec[:, :, 0] = np.clip(108 + (index % 4)*5 + 7*grain, 85, 144)
    normal = np.full((64, 64, 4), (128, 128, 255, 255), dtype=float)
    normal[:, :, :2] += rng.normal(0, 1.25, (64, 64, 2))
    ink = np.full((64, 64), ".", dtype="U1")

    # Broad highlights follow the spine's rounded cross-section. Relief stays
    # in the normal channels so a shader cannot displace the tiny UV islands.
    spine = diffuse[:h, :w]
    u = np.linspace(0, 1, w)
    roll = .54 + .61*np.sin(u*np.pi)**.58 - .14*u
    spine *= roll[None, :, None]
    spine[:, 1] += (18, 12, 9)
    spine[0] += 22
    spine[-1] *= .6
    normal[:h, :w, 0] += (u-.5)*61
    for r in b.ribs:
        spine[r] *= 1.28
        spine[r+1] *= .56
        normal[r-1, :w, 1] -= 11
        normal[r+1, :w, 1] += 11
    for row, stamp in b.ornaments:
        mask = pattern(stamp)
        rows, cols = mask.shape
        assert row+rows <= h and cols <= w, b.name
        left = (w-cols)//2
        ink[row:row+rows, left:left+cols] = mask

    cover = diffuse[:h, 16:16+d]
    cover[:, 1] *= .52
    cover[:, 2] += (20, 15, 8)
    cover[[0, -1]] *= .67
    cover[:, -1] *= .67
    motif = pattern(b.device)
    rows, cols = motif.shape
    x0, y0 = 16+(d-cols)//2+1, (h-rows)//2
    ink[y0:y0+rows, x0:x0+cols] = motif
    border = ink[:h, 16:16+d]
    border_style = (index+5*alternate) % len(BOOKS)
    if border_style in (0, 2, 6, 7, 9):
        border[[2, -3], 3:-2] = "#"
        border[2:-2, [3, -3]] = "#"
    elif border_style in (1, 3, 8, 11):
        for y in (2, h-5):
            for x in (3, d-6):
                border[y:y+3, x:x+3] = pattern(".#./#.#/.#.")
    else:
        border[[2, -3], 3:-2] = "+"
        border[2:-2, [3, -3]] = "+"

    # One mask drives both the inlay colour and the LabPBR material.
    diffuse[ink == "+"] *= .54
    for code, color in (("*", (43, 29, 22)), ("!", (166, 133, 95)), ("r", (77, 33, 27))):
        mask = ink == code
        diffuse[mask] = color + grain[mask, None]*5
    foil = ink == "#"
    # Flat leaf colour. The shader supplies all specular highlights.
    diffuse[foil] = GOLD_LEAF
    spec[foil] = POLISHED_METAL
    spec[ink == "+", 0] *= .72
    for channel, axis in enumerate((1, 0)):
        emboss = foil.astype(float) - (ink == "+")*.7
        normal[:, :, channel] += 5*(np.roll(emboss, 1, axis) - np.roll(emboss, -1, axis))

    # Matte leaves are separate from the leather boards and the gilding.
    paper = (201, 165, 112) if index % 3 else (216, 189, 142)
    pages = diffuse[33:31+d, 1:w-1]
    pages[:] = paper + rng.normal(0, 12, (1, w-2, 1))
    pages[[0, -1]] *= .72
    spec[33:31+d, 1:w-1] = (36, 6, 36, 255)
    normal[33:31+d, 1:w-1] = (128, 128, 255, 255)

    # Replicate edge texels across the padding so colour and materials stay
    # registered through the game's lower atlas mip levels.
    maps = {"": diffuse, "_s": spec, "_n": normal}
    for image in maps.values():
        for x, y, a, c in ((0, 0, w, h), (16, 0, d, h), (0, 32, w, d)):
            image[y:y+c, x+a:x+a+4] = image[y:y+c, x+a-1:x+a]
            image[y+c:y+c+4, x:x+a+4] = image[y+c-1:y+c, x:x+a+4]
    return maps


def leather(index):
    """Two complete sets of UV islands on one 64px sheet with matching LabPBR maps."""
    base = paint_binding(index, False)
    other = paint_binding(index, True)
    for key, image in base.items():
        image[:, 48:64] = other[key][:, :16]        # spine above pages
        image[32:64, 16:48] = other[key][:32, 16:48]  # cover
    return {key: rgb(image) for key, image in base.items()}
