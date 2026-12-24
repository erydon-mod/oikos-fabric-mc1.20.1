"""Author Oikos shelf geometry in texels. Origin is the bottom left as seen from north."""
from materials import BOOKS

# Two rows per selection, top first. Runs of volumes and small horizontal stacks
# are intentional. No runtime layout generation or random blockstate variants.
ROWS = (
    ("0031855994",    "74422611a3"),
    ("33a776220",     "8584[920]11"),
    ("[6934]5511a",   "086671114a"),
    ("488b125661",    "1100aa2935"),
    ("977330045",     "4422[3091]55"),
    ("2144b77880",    "699116335"),
    ("556bb33180",    "4a[6208]677"),
    ("17a0966a15",    "3300112244"),
    ("89007[325]",    "2a1128bb64"),
    ("1122997441",    "580333aa76"),
    ("63a7455264",    "[976]a88044"),
    ("2bb1167345",    "45a0933778"),
)
DIRECTIONS = ("north", "east", "south", "west")


def units(values):
    return [v/4 for v in values]


def box(x, y, z, w, h, d, faces):
    return {"from": units((64-x-w, y, z)), "to": units((64-x, y+h, z+d)), "faces": faces}


def cabinet():
    def wood(x, y, z, w, h, d, faces, outer=""):
        return box(x, y, z, w, h, d, {
            face: {"texture": "#wood", **({"cullface": face} if face in outer.split() else {})}
            for face in faces.split()
        })

    # One quad per outer panel. Each inner shelf is closed at the back by the
    # same solid centre divider. Exclude all permanently buried end faces.
    panels = "up down west east"
    rim = "north south"
    return [
        wood(0, 0, 0, 64, 64, 64, panels, panels),
        wood(0, 0, 0, 3, 64, 64, "north south west", rim),
        wood(61, 0, 0, 3, 64, 64, "north south east", rim),
        wood(3, 0, 0, 58, 3, 64, "north south up", rim),
        wood(3, 30, 0, 58, 4, 64, "north south up down", rim),
        wood(3, 61, 0, 58, 3, 64, "north south down", rim),
        wood(3, 3, 30, 58, 58, 4, rim),
    ]


def bindings(elements):
    used = {f["texture"][1:] for e in elements for f in e["faces"].values()}
    return {f"b{i}": f"oikos:block/leather/{i}" for i in range(len(BOOKS)) if f"b{i}" in used}


def volume(index, x, y, z, flat=False):
    b = BOOKS[index]
    w, h, d = b.width, b.height, b.depth

    def face(a, c, width, height, angle=0):
        f = {"texture": f"#b{index}", "uv": units((a, c, a+width, c+height))}
        if angle:
            f["rotation"] = angle
        return f

    cover = face(16, 0, d, h)
    # Leaf ends and covers have separate UVs. The spine is facing the reader.
    # Neither the standing volumes' feet nor the backs can be seen.
    if not flat:
        return box(x, y, z, w, h, d, {
            "north": face(0, 0, w, h), "up": face(0, 32, w, d),
            "east": face(16+d, 0, -d, h), "west": cover,
        })
    return box(x, y, z, h, w, d, {
        "north": face(0, 0, w, h, 90), "up": face(16, 0, d, h, 90),
        "east": face(0, 32, w, d, 270), "west": face(0, 32, w, d, 90),
    })


def row(spec, y, seed):
    import re
    groups = re.findall(r"\[[0-9ab]+\]|[0-9ab]", spec)
    assert "".join(groups) == spec
    spans = []
    for group in groups:
        spans.append(max(BOOKS[int(c, 16)].height for c in group[1:-1])
                     if group.startswith("[") else BOOKS[int(group, 16)].width)
    assert sum(spans) <= 58, (spec, sum(spans))
    # A shelf of books pushed back against the same line keeps matching
    # volumes together, without needing hidden geometry between each pair.
    breaks = [i for i in range(1, len(groups)) if groups[i] != groups[i-1]]
    split = breaks[seed % len(breaks)]
    gap = (58-sum(spans))/3
    x = 3+gap
    books = []
    for i, group in enumerate(groups):
        if i == split:
            x += gap
        offset = round(4*x)/4
        if group.startswith("["):
            bottom = y
            for j, c in enumerate(group[1:-1]):
                idx = int(c, 16)
                b = BOOKS[idx]
                dx = (spans[i]-b.height)/2
                book = volume(idx, offset+dx, bottom, 5+j%2, True)
                # The upper book rests on the lower one. An overhanging
                # cover needs its underside, even when the gap is tiny.
                if j:
                    book["faces"]["down"] = dict(book["faces"]["up"])
                books.append(book)
                bottom += b.width
            assert bottom-y <= 27
        else:
            idx = int(group, 16)
            z = max(3, 24 + seed % 2 - BOOKS[idx].depth)
            books.append(volume(idx, offset, y, z))
        x += spans[i]
    # Closed joints: discard an end only if another volume covers it
    # completely. Preserve the visible sliver of every protruding cover.
    for book in books:
        a, b = book["from"], book["to"]
        if a[0] == .75:
            book["faces"].pop("west", None)
        if b[0] == 15.25:
            book["faces"].pop("east", None)
        for other in books:
            if book is other:
                continue
            c, d = other["from"], other["to"]
            if c[2] <= a[2] and d[2] >= b[2]:
                if c[1] <= a[1] and d[1] >= b[1]:
                    if a[0] == d[0]:
                        book["faces"].pop("west", None)
                    if b[0] == c[0]:
                        book["faces"].pop("east", None)
                if c[0] <= a[0] and d[0] >= b[0]:
                    if a[1] == d[1]:
                        book["faces"].pop("down", None)
                    if b[1] == c[1]:
                        book["faces"].pop("up", None)
    return books


def layout(number):
    top, lower = ROWS[number]
    return row(top, 34, number*3) + row(lower, 3, number*3+1)


def reverse(books):
    """Rotate the far bank 180 degrees for the static inventory model."""
    for e in books:
        a, b = e["from"], e["to"]
        faces = {}
        for direction, face in e["faces"].items():
            if direction in DIRECTIONS:
                faces[DIRECTIONS[(DIRECTIONS.index(direction)+2) % 4]] = face
            else:
                faces[direction] = {**face, "rotation": (face.get("rotation", 0)+180) % 360}
        yield {"from": [16-b[0], a[1], 16-b[2]], "to": [16-a[0], b[1], 16-a[2]], "faces": faces}
