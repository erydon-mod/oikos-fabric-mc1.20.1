"""Orthographic design proofs of the shipped Minecraft elements, with studio lighting."""
from math import cos, radians, sin
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from generate import ASSETS
from materials import BOOKS, WOODS

OUT = Path(__file__).resolve().parents[1]/"docs"
PAPER, INK, COPPER = "#f6f2e9", "#302a24", "#885c36"


def resource(key):
    return json.loads((ASSETS/"models/block"/(key+".json")).read_text(encoding="utf8"))


def texture(key):
    return np.array(Image.open(ASSETS/"textures/block"/(key+".png")), dtype=float)


def material(key):
    return tuple(texture(key+suffix) for suffix in ("", "_s", "_n"))


def studio(maps, face, tx, ty, lx, ly, lz, light):
    """Softbox study using the shipped material channels, independent of a shader preset."""
    address = ty.astype(int).clip(0, 63), tx.astype(int).clip(0, 63)
    color, spec, normal = (image[address] for image in maps)
    gloss = spec[:, 0] / 255
    metal = spec[:, 1] == 231
    tint = np.where(metal[:, None], color / 255, np.array((1., .96, .87)))
    fresnel = np.where(metal, .74, spec[:, 1] / 255)
    nx, ny = (normal[:, :2].T-128) / 128
    # A long rectangular window reflected in the upper left of the case.
    location = {"up": (lx-.63*lz+5)/64, "west": (lz+.25*ly-9)/64,
                "north": (lx+.44*ly-31)/64}[face]
    spread = .07 + .52*(1-gloss)
    falloff = np.exp(-((location+1.8*nx-.75*ny)/spread)**2)
    energy = {"north": .65, "up": 2.25, "west": 1.05}[face]
    shine = np.sqrt(fresnel)*gloss*energy*(.07+.52*falloff)
    return (color+190*tint*shine[:, None])*np.asarray(light).reshape(-1, 1)


def render(wood, layout, size, yaw=24, pitch=15, position=(0, 0, 0), joins=0):
    """Depth-test the three visible orientations using their actual UV rectangles."""
    cabinet = resource("bookshelf")
    books = resource(f"books/{layout}")
    x, y, z = position
    phases = {"north": (-x-1, -y), "up": (x, z), "west": (z, -y)}
    boards = {f: material(f"{wood}/{(v%6)*6+u%6}") for f, (u, v) in phases.items()}
    art = {f"#b{i}": material(f"leather/{i}") for i in range(len(BOOKS))}
    lo, hi = (0 if joins & 1 else 3), (64 if joins & 2 else 61)
    a, b = radians(yaw), radians(pitch)
    ca, sa, cb, sb = cos(a), sin(a), cos(b), sin(b)
    basis = np.array([[ca, 0, sa], [sa*sb, -cb, -ca*sb], [sa*cb, sb, -ca*cb]])
    w, h = np.ceil(size*np.sum(abs(basis[:2]), axis=1)).astype(int)+2
    pixels = np.zeros((h, w, 4), dtype=np.uint8)
    depth = np.full((h, w), -np.inf)
    for e in cabinet["elements"] + books["elements"]:
        x0, y0, z0 = np.array(e["from"])*4
        x1, y1, z1 = np.array(e["to"])*4
        left, right = 64-x1, 64-x0
        if joins and "north" in e["faces"] and e["faces"]["north"]["texture"] != "#wood":
            left = lo + (left-3)*(hi-lo)/58
            right = lo + (right-3)*(hi-lo)/58
        for face, data in e["faces"].items():
            if data.get("tintindex", 0) & joins:
                continue
            if face == "north":
                start = (left, y1, z0)
                axes = ((right-left, 0, 0), (0, y0-y1, 0))
            elif face == "west" and yaw:
                start = (right, y1, z0)
                axes = ((0, 0, z1-z0), (0, y0-y1, 0))
            elif face == "up" and pitch:
                start = (right, y1, z0)
                axes = ((left-right, 0, 0), (0, 0, z1-z0))
            else:
                continue
            origin = basis @ (np.array(start)-32) * size/64 + (w/2, h/2, 0)
            u, v = np.array(axes) @ basis.T * size/64
            corners = np.array([origin, origin+u, origin+v, origin+u+v])
            l, t = np.floor(corners.min(axis=0)[:2]).astype(int)
            r, bottom = np.ceil(corners.max(axis=0)[:2]).astype(int)
            j, i = np.mgrid[t:bottom, l:r] + .5
            inv = np.linalg.inv(np.column_stack((u[:2], v[:2])))
            s = inv[0, 0]*(i-origin[0])+inv[0, 1]*(j-origin[1])
            q = inv[1, 0]*(i-origin[0])+inv[1, 1]*(j-origin[1])
            d = origin[2]+s*u[2]+q*v[2]
            visible = (s>=0)&(s<1)&(q>=0)&(q<1)&(d>depth[t:bottom, l:r])
            if not np.any(visible):
                continue
            depth[t:bottom, l:r][visible] = d[visible]
            s, q = s[visible], q[visible]
            lx, ly, lz = [start[k]+s*axes[0][k]+q*axes[1][k] for k in range(3)]
            is_wood = data["texture"] == "#wood"
            if is_wood:
                tex = boards[face]
                tx, ty = {"north": (lx, 64-ly), "west": (lz, 64-ly), "up": (64-lx, lz)}[face]
            else:
                tex = art[data["texture"]]
                for _ in range(data.get("rotation", 0)//90):
                    s, q = q, 1-s
                p0, p1, p2, p3 = np.array(data["uv"])*4
                tx, ty = p0+(p2-p0)*s, p1+(p3-p1)*q
            light = {"north": 1.09, "west": .84, "up": 1.21}[face]
            inside = not is_wood or (face=="up" and y1<64) or (face=="west" and right<64) or (face=="north" and z0>0)
            if inside:
                ceiling = np.where(ly>31, 61, 30)
                cut = ceiling-ly
                if lo:
                    cut = np.minimum(cut, lx-lo)
                if hi < 64:
                    cut = np.minimum(cut, hi-lx)
                cut = cut.clip(0)
                light = light*(1-.47*np.exp(-cut/2.3))*np.exp(-.026*(lz-4))
                if is_wood and face == "north":
                    light *= .55
            elif face == "north":
                edge = np.minimum.reduce([ly, 64-ly, abs(ly-30), abs(ly-61)])
                if lo:
                    edge = np.minimum(edge, lx)
                if hi < 64:
                    edge = np.minimum(edge, 64-lx)
                light = light + .18*np.exp(-edge/.42)
            target = pixels[t:bottom, l:r]
            color = studio(tex, face, tx, ty, lx, ly, lz, light)
            target[visible, :3] = np.clip(color, 0, 255)
            target[visible, 3] = 255
    return Image.fromarray(pixels)


def font(size, serif=False):
    names = ("georgia.ttf", "DejaVuSerif.ttf") if serif else ("segoeui.ttf", "DejaVuSans.ttf")
    for name in names:
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default(size=size)


def put(canvas, image, x, y):
    canvas.paste(image, (x-image.width//2, y), image)


def proof():
    page = Image.new("RGB", (1680, 1080), PAPER)
    draw = ImageDraw.Draw(page)
    draw.text((70, 36), "E R Y D O N    /    O I K O S", fill=COPPER, font=font(23))
    draw.text((67, 75), "The leather-bound bookshelf", fill=INK, font=font(53, True))
    draw.text((1608, 115), "64×     /     Double-sided     /     Design study", fill=COPPER, font=font(23), anchor="rs")
    draw.line((70, 162, 1610, 162), fill="#cdbba6", width=2)
    for i, wood in enumerate(WOODS):
        x = 313 + i*527
        layer = Image.new("L", page.size)
        ImageDraw.Draw(layer).ellipse((x-206, 596, x+200, 683), 92)
        page.paste("#593825", mask=layer.filter(ImageFilter.GaussianBlur(25)))
        view = render(wood, (0, 4, 10)[i], 714, 23, 16)
        put(page, view.resize((view.width//2, view.height//2), Image.Resampling.LANCZOS), x, 211)
        draw.text((x, 704), "Polished "+wood, fill=INK, font=font(31, True), anchor="mt")
    draw.line((70, 779, 1610, 779), fill="#cdbba6", width=2)
    for i, book in enumerate(BOOKS):
        x = 133 + i*128
        spine = Image.fromarray(texture(f"leather/{i}").astype(np.uint8)[:book.height, :book.width])
        spine = spine.resize((book.width*7, book.height*7), Image.Resampling.NEAREST)
        page.paste(spine, (x-spine.width//2, 994-spine.height))
        draw.text((x, 1013), book.name, fill=INK, font=font(21), anchor="mt")
    page.save(OUT/"bookshelf.png")


def selections():
    page = Image.new("RGB", (1520, 1222), PAPER)
    draw = ImageDraw.Draw(page)
    draw.text((58, 36), "Oikos    /    The twelve shelf arrangements", font=font(39, True), fill=INK)
    for i in range(12):
        x, y = 220 + (i % 4)*360, 121 + (i//4)*362
        view = render("walnut", i, 616, 0, 0, (i%4, 2-i//4, 0))
        put(page, view.resize((309, 309), Image.Resampling.LANCZOS), x, y)
        draw.text((x, y+319), f"{i+1:02d}", fill=COPPER, font=font(19), anchor="mt")
    page.save(OUT/"arrangements.png")


def pair(x, y, z):
    # Mirror Synapheia.books with Java's unsigned 32-bit operations.
    bits = 0xffffffff
    n = (x*0x8da6b343 ^ y*0xd8163841 ^ z*0xcb1ab31f) & bits
    n = (n ^ (n >> 16))*0x7feb352d & bits
    n = (n ^ (n >> 15))*0x846ca68b & bits
    slot = (n ^ (n >> 16)) % 30
    base = ((x ^ y ^ z) & 1)*6
    return base + slot%6, base + (slot%6 + 1 + slot//6)%6


def wall():
    assert pair(4, -12, 7) == (9, 8)
    assert pair(-17, 64, -1) == (5, 4)
    page = Image.new("RGB", (1700, 794), PAPER)
    draw = ImageDraw.Draw(page)
    draw.text((60, 44), "Oikos    /    A walnut library divider", font=font(44, True), fill=INK)
    draw.text((1638, 81), "Six blocks     /     Two views", fill=COPPER, font=font(24), anchor="rs")
    for side, label in enumerate(("Front", "Reverse")):
        left = 58+816*side
        draw.text((left, 132), label, font=font(27, True), fill=COPPER)
        for column in range(3):
            for row in range(2):
                # This location displays all twelve designs across the two sides.
                x = 11+column if side else 13-column
                y, z = 65-row, 3
                design = pair(x, y, z)[side]
                # Viewed from the south, the horizontal tile coordinate is +x.
                pos = (-x-1 if side else x, y, z)
                view = render("walnut", design, 512, 0, 0, pos, joins=(2, 3, 1)[column])
                panel = view.crop((1, 1, 513, 513)).resize((256, 256), Image.Resampling.LANCZOS)
                page.paste(panel, (left+column*256, 194+row*256))
    page.save(OUT/"library.png")


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True)
    proof()
    selections()
    wall()
