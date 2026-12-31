#!/usr/bin/env python3
"""Draws the character creator's skin, faces and clothes. Needs Pillow.
Run from anywhere: python3 tools/hair/build_looks.py [sheet.png]   (the sheet shows every face and outfit)

Bodies use Minecraft's skin layout at twice the size, 128 by 128. Faces are 16 by 16 and cover the front of the head.
Pure colours are replaced in game (client/look/LookTextures): red takes the first colour, green the second, blue the
skin colour. 200 is the plain colour, less is shadow and more is highlight. Everything else stays as drawn.

    file            red          green
    outfit/*.png    main         trim
    eyes/*.png      iris         eyebrows, which follow the hair
"""
import pathlib
import sys

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/dragonblocksuper/textures"
OUT = ROOT / "entity/player/look"

# Both eyes have to fit in here, so that one scouter lens covers either of them. Columns count from the outer edge.
EYE_COLUMNS, EYE_ROWS = 6, range(6, 12)
EYE_LEFT = 1

# Corner of each box in the skin, its size, and the same for its outer layer.
PARTS = {"head": ((0, 0), (8, 8, 8), (32, 0)), "body": ((16, 16), (8, 12, 4), (16, 32)),
         "right_arm": ((40, 16), (4, 12, 4), (40, 32)), "left_arm": ((32, 48), (4, 12, 4), (48, 48)),
         "right_leg": ((0, 16), (4, 12, 4), (0, 32)), "left_leg": ((16, 48), (4, 12, 4), (0, 48))}
SIDES = ("right", "front", "left", "back")


def main(v=200): return (v, 0, 0, 255)
def trim(v=200): return (0, v, 0, 255)
def skin(v=200): return (0, 0, v, 255)
def plain(r, g=None, b=None): return (r, r if g is None else g, r if b is None else b, 255)


class Body:
    """One layout, drawn face by face. Positions are in half pixels from the face's top left corner."""

    def __init__(self, slim):
        self.image = Image.new("RGBA", (128, 128))
        self.slim = slim

    def face(self, part, side, outer=False):
        (u, v), (w, h, d), over = PARTS[part]
        if outer:
            u, v = over
        if self.slim and part.endswith("arm"):
            w = 3
        x, y, width, height = {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                               "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h),
                               "back": (u + 2 * d + w, v + d, w, h)}[side]
        return x * 2, y * 2, width * 2, height * 2

    def size(self, part, side):
        return self.face(part, side)[2:]

    def put(self, part, side, x, y, color, outer=False):
        left, top, width, height = self.face(part, side, outer)
        if 0 <= x < width and 0 <= y < height:
            self.image.putpixel((left + x, top + y), color)

    def fill(self, part, side, color, y0=0, y1=99, x0=0, x1=99, outer=False):
        """`color` is a colour, or a function of the position and size that may return None to leave a gap."""
        width, height = self.size(part, side)
        for y in range(max(0, y0), min(height, y1)):
            for x in range(max(0, x0), min(width, x1)):
                c = color(x, y, width, height) if callable(color) else color
                if c:
                    self.put(part, side, x, y, c, outer)

    def wrap(self, part, color, y0=0, y1=99, outer=False):
        for side in SIDES:
            self.fill(part, side, color, y0, y1, outer=outer)

    def caps(self, part, top=None, bottom=None, outer=False):
        for side, color in (("top", top), ("bottom", bottom)):
            if color:
                self.fill(part, side, color, outer=outer)


def cloth(tint, folds=(), base=200):
    """Flat colour with darker edges, a lit left shoulder and a few fold lines given as (x, y, length, slope)."""
    def at(x, y, w, h):
        v = base
        if x == 0 or x == w - 1:
            v -= 30
        if y >= h - 2:
            v -= 18
        for fx, fy, length, slope in folds:
            step = y - fy
            if 0 <= step < length and x == (fx + int(step * slope)) % w:
                v -= 42
            elif 0 <= step < length and x == (fx + 1 + int(step * slope)) % w:
                v += 16
        return tint(max(60, min(235, v)))
    return at


def bare(x, y, w, h):
    v = 200
    if x == 0 or x == w - 1:
        v -= 22
    return skin(v)


def draw_skin(slim):
    """The body without clothes: plain shorts, simple muscles and ears."""
    b = Body(slim)
    for part in PARTS:
        b.wrap(part, bare)
        b.caps(part, skin(206), skin(160))
    # Head: jaw shadow, ears and a nose
    for side in SIDES:
        b.fill("head", side, skin(178), 14, 16)
        b.fill("head", side, skin(192), 0, 3)
    for side in ("right", "left"):
        front = 9 if side == "right" else 4
        b.fill("head", side, skin(172), 7, 12, front, front + 3)
        b.fill("head", side, skin(212), 7, 11, front + (0 if side == "right" else 1), front + (2 if side == "right" else 3))
        b.fill("head", side, skin(158), 9, 10, front + 1, front + 2)
    b.fill("head", "front", skin(168), 11, 12, 7, 9)
    b.fill("head", "front", skin(214), 10, 11, 7, 8)
    # Chest and stomach
    b.fill("body", "front", skin(174), 8, 9, 2, 14)
    b.fill("body", "front", skin(174), 2, 18, 8, 9)
    for y in (12, 15):
        b.fill("body", "front", skin(182), y, y + 1, 4, 12)
    b.fill("body", "back", skin(176), 2, 17, 7, 9)
    for part in ("right_arm", "left_arm"):
        b.wrap(part, lambda x, y, w, h: skin(176), 9, 10)
        b.wrap(part, lambda x, y, w, h: skin(184) if x % 2 else None, 22, 24)
    # Shorts
    for part, y0, y1 in (("body", 19, 24), ("right_leg", 0, 7), ("left_leg", 0, 7)):
        b.wrap(part, lambda x, y, w, h: plain(58, 62, 78) if 0 < x < w - 1 else plain(46, 50, 64), y0, y1)
    b.caps("body", bottom=plain(46, 50, 64))
    return b


def draw_gi(slim):
    """A martial arts gi: loose top over an undershirt, sash, wristbands and boots."""
    b = Body(slim)
    folds = ((3, 9, 7, -0.3), (11, 7, 9, 0.35))
    b.wrap("body", cloth(main, folds))
    b.caps("body", main(214), main(150))
    # The wide collar, with the undershirt inside
    for y in range(0, 10):
        half = 5 - y // 2
        b.fill("body", "front", main(150), y, y + 1, 7 - half, 9 + half)
        b.fill("body", "front", trim(190 if y > 1 else 168), y, y + 1, 8 - half, 8 + half)
    b.fill("body", "front", skin(186), 0, 2, 5, 11)
    b.fill("body", "front", skin(170), 2, 3, 6, 10)
    b.fill("body", "back", trim(180), 0, 2, 4, 12)
    b.fill("body", "back", main(150), 2, 3, 3, 13)
    # Sash, raised a little, with its knot and ends
    for outer in (False, True):
        b.wrap("body", lambda x, y, w, h: trim(214 if y == 17 else 150 if y == 20 else 188), 17, 21, outer=outer)
    b.fill("body", "front", trim(226), 17, 21, 3, 6, outer=True)
    b.fill("body", "front", trim(150), 20, 21, 3, 6, outer=True)
    b.fill("body", "front", trim(196), 21, 24, 2, 4, outer=True)
    b.fill("body", "front", trim(172), 21, 24, 5, 7, outer=True)
    for part in ("right_arm", "left_arm"):
        # Short sleeve over the undershirt's sleeve
        b.wrap(part, cloth(trim), 0, 11)
        b.wrap(part, trim(150), 10, 11)
        b.caps(part, main(214))
        b.wrap(part, cloth(main, ((2, 1, 6, 0.3),)), 0, 7)
        b.wrap(part, cloth(main, ((2, 1, 6, 0.3),)), 0, 8, outer=True)
        b.wrap(part, main(146), 7, 8, outer=True)
        b.caps(part, main(216), outer=True)
        # Wristband
        for outer in (False, True):
            b.wrap(part, lambda x, y, w, h: trim(216 if y == 16 else 150 if y == 20 else 190), 16, 21, outer=outer)
    for part in ("right_leg", "left_leg"):
        b.wrap(part, cloth(main, ((2, 2, 12, 0.2), (5, 6, 9, -0.25))), 0, 18)
        b.caps(part, main(180), plain(196, 178, 140))
        # Baggy where it meets the boot
        b.wrap(part, cloth(main, ((1, 11, 6, 0.4), (5, 11, 6, -0.3)), 208), 11, 17, outer=True)
        b.wrap(part, main(140), 16, 17, outer=True)
        b.wrap(part, lambda x, y, w, h: trim(214 if y == 17 else 186), 17, 23)
        b.wrap(part, plain(214, 200, 164), 22, 24)
        b.fill(part, "front", plain(226, 190, 88), 18, 21, 3, 5)
        b.fill(part, "front", trim(140), 19, 20, 3, 5)
    return b


def draw_saiyan(slim):
    """The stretch suit worn under Saiyan armour, with gloves and boots."""
    b = Body(slim)
    b.wrap("body", cloth(main))
    b.caps("body", main(208), main(150))
    # Collar and muscles
    b.fill("body", "front", skin(186), 0, 1, 5, 11)
    b.fill("body", "front", main(150), 1, 2, 4, 12)
    b.fill("body", "front", main(156), 8, 9, 2, 14)
    b.fill("body", "front", main(166), 3, 19, 8, 9)
    b.fill("body", "front", main(224), 4, 6, 3, 6)
    b.fill("body", "front", main(224), 4, 6, 10, 13)
    for y in (12, 15, 18):
        b.fill("body", "front", main(170), y, y + 1, 4, 12)
    b.fill("body", "back", main(160), 2, 20, 7, 9)
    b.fill("body", "back", main(168), 9, 10, 2, 14)
    for part in ("right_arm", "left_arm"):
        b.wrap(part, cloth(main, ((3, 1, 5, 0.4),)))
        b.caps(part, main(212), plain(226, 226, 220))
        b.wrap(part, main(164), 9, 10)
        glove = lambda x, y, w, h: plain(236, 236, 230) if 0 < x < w - 1 else plain(204, 206, 206)
        b.wrap(part, glove, 14, 24)
        b.wrap(part, plain(184, 188, 194), 19, 20)
        b.wrap(part, lambda x, y, w, h: plain(246) if y == 14 else trim(200) if y == 15 else plain(214, 216, 216),
               14, 17, outer=True)
    for part in ("right_leg", "left_leg"):
        b.wrap(part, cloth(main, ((3, 2, 8, 0.2),)))
        b.caps(part, main(180), plain(120, 116, 110))
        b.wrap(part, main(164), 10, 11)
        boot = lambda x, y, w, h: plain(236, 236, 230) if 0 < x < w - 1 else plain(204, 206, 206)
        b.wrap(part, boot, 13, 24)
        b.wrap(part, plain(184, 188, 194), 19, 20)
        b.wrap(part, lambda x, y, w, h: plain(246) if y == 13 else plain(214, 216, 216), 13, 15, outer=True)
        b.fill(part, "front", trim(200), 20, 24)
        b.fill(part, "front", trim(228), 20, 21, 2, 6)
        b.fill(part, "front", trim(150), 23, 24)
        for side in ("right", "left"):
            b.fill(part, side, plain(120, 116, 110), 23, 24)
        b.fill(part, "back", plain(120, 116, 110), 23, 24)
    return b


def draw_street(slim):
    """A short open jacket over a shirt, with jeans and trainers."""
    b = Body(slim)
    b.wrap("body", cloth(trim, ((5, 6, 8, 0.2), (10, 8, 7, -0.2))))
    b.caps("body", main(210), plain(44, 52, 74))
    b.fill("body", "front", skin(186), 0, 1, 5, 11)
    b.fill("body", "front", trim(150), 1, 2, 5, 11)

    def jacket(x, y, w, h):
        edge = 4 if y < 3 else 5
        if edge <= x < w - edge:
            return None
        v = 226 if y < 3 else 200
        if x in (edge - 1, w - edge):
            v = 150
        elif x in (0, w - 1):
            v -= 30
        elif y in (10, 11) and x in (1, 2, w - 3, w - 2):
            v = 156
        return main(v)
    for outer in (False, True):
        b.fill("body", "front", jacket, 0, 17, outer=outer)
        b.fill("body", "front", lambda x, y, w, h: main(148) if jacket(x, 9, w, h) else None, 16, 18, outer=outer)
        for side in ("right", "left", "back"):
            b.fill("body", side, cloth(main, ((4, 5, 8, 0.3),)), 0, 16, outer=outer)
            b.fill("body", side, main(148), 16, 18, outer=outer)
    b.fill("body", "back", main(226), 0, 2, outer=True)
    # A plain ring on the back, in the shirt's colour
    ring = ("..####..", ".######.", "##....##", "##....##", "##....##", "##....##", ".######.", "..####..")
    for outer in (False, True):
        for y, row in enumerate(ring):
            for x, mark in enumerate(row):
                if mark == "#":
                    b.put("body", "back", x + 4, y + 5, trim(200), outer)
    b.wrap("body", lambda x, y, w, h: plain(92, 62, 40) if y < 21 else plain(58, 70, 104), 19, 24)
    b.fill("body", "front", plain(226, 196, 96), 19, 21, 7, 9)
    for part in ("right_arm", "left_arm"):
        b.wrap(part, cloth(main, ((2, 3, 8, 0.3), (5, 10, 7, -0.3))), 0, 20)
        b.caps(part, main(212))
        b.wrap(part, cloth(main, ((2, 3, 8, 0.3), (5, 10, 7, -0.3))), 0, 19, outer=True)
        b.wrap(part, lambda x, y, w, h: trim(196) if y == 4 else None, 4, 5, outer=True)
        b.wrap(part, main(146), 18, 20, outer=True)
        b.caps(part, main(214), outer=True)

    def jeans(x, y, w, h):
        v = 0 if 0 < x < w - 1 else -12
        v += 12 if (x + y) % 5 == 0 and y > 6 else 0
        return plain(64 + v, 78 + v, 114 + v)
    for part in ("right_leg", "left_leg"):
        b.wrap(part, jeans, 0, 19)
        b.wrap(part, plain(84, 98, 134), 17, 19)
        b.caps(part, plain(58, 70, 104), plain(150))
        b.wrap(part, lambda x, y, w, h: main(200 if 0 < x < w - 1 else 170), 19, 22)
        b.wrap(part, plain(232, 232, 226), 22, 24)
        b.fill(part, "front", plain(240), 19, 21, 3, 5)
    return b


# Faces. Six columns from the outer edge of the face inward, six rows down. The other eye is the mirror image.
#   B eyebrow   L lash   W white   w shaded white   I iris   i dark iris   P pupil   S skin shadow
EYES = {
    "hero": ("......", "BBBB..", "...BB.", ".LLLL.", ".WWIP.", ".WWiP."),
    "fierce": ("B.....", "BBB...", "..BBBB", ".LLLLS", "..WWIP", "...S.."),
    "calm": ("......", ".BBBB.", "......", ".LLLL.", ".WIPW.", ".WiPW."),
    "bright": (".BBB..", "......", ".LLLL.", ".WIPP.", ".WIPP.", ".Wii.."),
    "graceful": ("......", "..BBB.", "L.....", ".LLLL.", ".LWIP.", "..WiP."),
    "cold": ("......", ".BBBBB", "......", "SLLLLL", "..WiW.", ".SSS.."),
}
PALETTE = {"B": trim(200), "L": plain(44, 36, 44), "W": plain(250, 250, 252), "w": plain(206, 212, 226),
           "I": main(200), "i": main(140), "P": plain(14, 13, 20), "S": skin(160),
           "M": plain(120, 52, 48), "m": skin(150), "T": plain(248, 246, 240), "R": plain(196, 104, 100)}

# Mouths: eight columns in the middle of the face, three rows down.
MOUTHS = {
    "neutral": ("........", "..MMMM..", "...mm..."),
    "smile": (".M....M.", "..MMMM..", "...mm..."),
    "grin": (".MMMMMM.", ".MTTTTM.", "..MMMM.."),
    "smirk": ("......M.", "..MMMM..", "...mm..."),
    "stern": ("........", ".MMMMMM.", ".m....m."),
    "soft": ("........", "..RRRR..", "...mm..."),
}


def draw_eyes(rows):
    image = Image.new("RGBA", (16, 16))
    assert len(rows) == len(EYE_ROWS)
    for y, row in zip(EYE_ROWS, rows):
        assert len(row) == EYE_COLUMNS, row
        for x, mark in enumerate(row):
            if mark != ".":
                image.putpixel((EYE_LEFT + x, y), PALETTE[mark])
                image.putpixel((15 - EYE_LEFT - x, y), PALETTE[mark])
    return image


def draw_mouth(rows):
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows, 12):
        assert len(row) == 8, row
        for x, mark in enumerate(row):
            if mark != ".":
                image.putpixel((4 + x, y), PALETTE[mark])
    return image


OUTFITS = {"gi": draw_gi, "saiyan": draw_saiyan, "street": draw_street}


def tint(image, first, second, skin_color):
    out = image.copy()
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            if a and (r > 0) + (g > 0) + (b > 0) == 1:
                color, v = (first, r) if r else (second, g) if g else (skin_color, b)
                out.putpixel((x, y), tuple(min(255, c * v // 200) for c in color) + (255,))
    return out


def front(body, back=False):
    """A flat front or back view of a finished 128 by 128 skin."""
    b = Body(False)
    view = Image.new("RGBA", (32, 64))
    spots = {"head": (8, 0), "body": (8, 16), "right_arm": (0, 16), "left_arm": (24, 16), "right_leg": (8, 40),
             "left_leg": (16, 40)}
    for part, (x, y) in spots.items():
        for outer in (False, True):
            u, v, w, h = b.face(part, "back" if back else "front", outer)
            view.alpha_composite(body.crop((u, v, u + w, v + h)), (32 - x - w if back else x, y))
    return view


if __name__ == "__main__":
    for folder in ("outfit", "eyes", "mouth"):
        (OUT / folder).mkdir(parents=True, exist_ok=True)
    for suffix, slim in (("", False), ("_slim", True)):
        draw_skin(slim).image.save(OUT / f"skin{suffix}.png")
        for name, outfit in OUTFITS.items():
            outfit(slim).image.save(OUT / "outfit" / f"{name}{suffix}.png")
    for name, rows in EYES.items():
        draw_eyes(rows).save(OUT / "eyes" / f"{name}.png")
    for name, rows in MOUTHS.items():
        draw_mouth(rows).save(OUT / "mouth" / f"{name}.png")
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (40 * 9, 68 * 2), (150, 178, 214, 255))
        colors = [((232, 110, 30), (40, 70, 150)), ((34, 50, 110), (214, 170, 60)), ((190, 50, 44), (240, 240, 236))]
        eyes, mouths = list(EYES.values()), list(MOUTHS.values())
        for i in range(6):
            body = tint(draw_skin(False).image, (0,) * 3, (0,) * 3, (236, 178, 134))
            if i < 3:
                body.alpha_composite(tint(list(OUTFITS.values())[i](False).image, *colors[i], (236, 178, 134)))
            body.alpha_composite(tint(draw_eyes(eyes[i]), ((40, 40, 48), (50, 110, 190), (40, 130, 90))[i % 3], (40, 42, 52), (236, 178, 134)), (16, 16))
            body.alpha_composite(tint(draw_mouth(mouths[i]), (0,) * 3, (0,) * 3, (236, 178, 134)), (16, 16))
            sheet.alpha_composite(front(body), (4 + i * 40, 2))
            if i < 3:
                sheet.alpha_composite(front(body, True), (4 + i * 40, 70))
            sheet.alpha_composite(body.crop((16, 16, 32, 32)).resize((32, 32), 0), (4 + (i + 3) * 40, 90))
        sheet.resize((sheet.width * 5, sheet.height * 5), 0).convert("RGB").save(sys.argv[1])
