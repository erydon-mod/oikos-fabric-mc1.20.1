"""Small, conventional inventory models for the layered wall linings."""


def inventory(style):
    # The single-layer item shows the decorated north face.
    elements = []

    def board(x0, y0, z0, x1, y1, z1, material="wood", turn=0):
        faces = {side: {"texture": "#" + material}
                 for side in ("north", "east", "south", "west", "up", "down")}
        element = {"from": [x0, y0, 8+z0/2], "to": [x1, y1, 8+z1/2], "faces": faces}
        if turn:
            element["rotation"] = {"origin": [(x0+x1)/2, (y0+y1)/2, 8+(z0+z1)/4],
                                   "angle": turn, "axis": "z"}
        elements.append(element)

    board(0, 0, 14, 16, 16, 16)
    board(0, 0, 12.25, 16, 1.25, 14)
    board(0, 1.25, 12.65, 16, 1.75, 14)
    if style == "georgian":
        board(0, 14.5, 12.5, 16, 14.8425, 14)
        board(0, 14.8425, 13.125, 16, 15.2825, 14)
        for i in range(19):
            centre = (i+.5)*16/19
            board(centre-.22875, 14.8425, 12.435, centre+.22875, 15.2825, 13.125)
        board(0, 15.2825, 12.385, 16, 15.5, 14)
        board(0, 15.5, 12, 16, 16, 14)
    else:
        board(0, 14.5, 12.5, 16, 15.25, 14)
        board(0, 15.25, 12, 16, 16, 14)
    for x in (0, 15):
        board(x, 1.75, 13, x+1, 14.5, 14)
    if style == "modern":
        for x in (.25, 15.25):
            for y in (2, 13.75):
                board(x, y, 12.8, x+.5, y+.5, 13)
    elif style == "gothic":
        # The same 64ths drawing as cabinets/fallback.cjs. Model-space X
        # and the Z rotation are reversed when looking at the north face.
        def rib(x, y, w, h, z, angle=0, material="wood"):
            board((64-x-w/2)/4, (y-h/2)/4, 12+z/4, (64-x+w/2)/4, (y+h/2)/4, 14, material, -angle)

        rib(32, 11.14, 52.14, 2.4, 1.61)
        rose = 40.57
        for s in (-1, 1):
            rib(32+s*24.87, 22.38, 2.4, 20.9, 1.65)
            rib(32+s*22.47, 38.29, 2.4, 13.06, 1.69, s*22.5)
            rib(32+s*15.97, 48.19, 12.2, 2.4, 1.73, -s*45)
            rib(32+s*5.94, 54.75, 13.48, 2.4, 1.79+s*.02, -s*22.5)
            rib(32+s*21.55, 52.79, 5.2, 5.2, 2.49, 45)
            rib(32+s*21.55, 52.79, 2.16, 2.16, 2.38, 45, "inlay")
            light = 32+s*10.76
            rib(light, 15.5, 20.9, 2.1, 2.21)
            rib(light, 20.7, 4.4, 4.4, 4.49, 45, "inlay")
            rib(32+s*8.1, rose, 1.82, 7.25, 2.46)
            rib(32, rose+s*8.1, 7.25, 1.82, 2.46)
            rib(32+s*5.97, rose, 1.18, 2.92, 2.15, 0, "inlay")
            rib(32, rose+s*5.97, 2.92, 1.18, 2.15, 0, "inlay")
            for a in (-1, 1):
                rib(light+a*9.4, 18.15, 2.1, 4.88, 2.25)
                rib(light+a*4.7, 24.9, 14.02, 2.1, 2.32+a*.02, -a*45)
                rib(32+s*5.73, rose+a*5.73, 7.25, 1.82, 2.51, -s*a*45)
                rib(32+s*1.81, rose+a*5.34, 2.35, 1.18, 2.19, -s*a*45, "inlay")
                rib(32+s*5.34, rose+a*1.81, 2.35, 1.18, 2.19, -s*a*45, "inlay")
                rib(32+s*2.44, rose+a*3.55, 1.18, 3.16, 2.23, 0, "inlay")
                rib(32+s*3.55, rose+a*2.44, 3.16, 1.18, 2.27, 0, "inlay")
    else:
        for x in (1.5, 14):
            board(x, 2.25, 12.75, x+.5, 11.75, 14)
        board(2, 2.25, 12.75, 14, 2.75, 14)
        for x in (1.5, 12.75):
            board(x, 11.75, 12.75, x+1.75, 12.25, 14)
        for x, angle in ((4, 45), (12, -45)):
            board(x-1.375, 12.625, 12.625, x+1.375, 13.125, 14, turn=angle)
        board(4.75, 13.5, 12.75, 11.25, 14, 14)
        board(2.5, 3.25, 13.25, 13.5, 11.25, 14)
        for index, angle in enumerate((0, 45, -45)):
            board(7.75, 5, 13.1-index*.025, 8.25, 9.5, 13.25, "inlay", angle)
        board(5.75, 7, 13, 10.25, 7.5, 13.25, "inlay")
    return elements
