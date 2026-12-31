#!/usr/bin/env python3
"""Builds the capsule item models and their shared texture.

Run from anywhere: python3 tools/capsule/build_capsule.py  (needs Pillow)
All lengths below are in multiples of the capsule's diameter, measured from the reference.
"""
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/dragonblocksuper"

# Total height of each size in item units (16 = one block). The shape and texture are shared.
SIZES = {"small": 10.0, "medium": 11.5, "large": 13.0}

BODY_HEIGHT = 2.68
DOME = 0.43
STEM_RADIUS = 0.12
CAP_RADIUS = 0.265
CAP_BOTTOM = 2.87
CAP_TOP = 3.13
BEVEL = 0.03
PRESS_TRAVEL = 0.14
PRESS_FRAMES = 3
SEGMENTS = 24

# Texture: the body wraps the whole width; flat swatches for the button sit underneath.
TEX = 256
PX = TEX / math.pi  # texels per diameter, the same both ways
BODY_ROWS = round(BODY_HEIGHT * PX)
STEM_SWATCH = (16, 244)
CAP_SWATCH = (48, 244)

SHELL = (198, 199, 203)
BLUE = (18, 76, 168)
BLACK = (22, 22, 26)
STEM = (66, 70, 74)
CAP = (156, 157, 162)

# Condensed capitals as strokes in a 1 x 1 box, y up.
GLYPHS = {
    "C": [[(1, .82), (.75, 1), (.25, 1), (0, .8), (0, .2), (.25, 0), (.75, 0), (1, .18)]],
    "A": [[(0, 0), (.5, 1), (1, 0)], [(.2, .36), (.8, .36)]],
    "P": [[(0, 0), (0, 1), (.72, 1), (1, .82), (1, .64), (.72, .47), (0, .47)]],
    "S": [[(1, .84), (.75, 1), (.25, 1), (0, .82), (0, .66), (.2, .53), (.8, .47), (1, .34),
           (1, .18), (.75, 0), (.25, 0), (0, .16)]],
    "U": [[(0, 1), (0, .2), (.25, 0), (.75, 0), (1, .2), (1, 1)]],
    "L": [[(0, 1), (0, 0), (1, 0)]],
    "E": [[(1, 1), (0, 1), (0, 0), (1, 0)], [(0, .52), (.75, .52)]],
}
WORD = "CAPSULE"
TEXT_BOTTOM, TEXT_TOP, TEXT_WIDTH = 0.76, 1.00, 0.86
LOGO_Y = 1.47
BANDS = [(0.49, 0.64), (2.00, 2.14)]


def decal_mask():
    """The lettering as seen from the front, so it can be wrapped without stretching."""
    scale = 400
    image = Image.new("L", (scale, round(BODY_HEIGHT * scale)), 0)
    draw = ImageDraw.Draw(image)
    letter = TEXT_WIDTH / (len(WORD) + (len(WORD) - 1) * 0.34)
    stroke = 0.038
    x = -TEXT_WIDTH / 2
    for char in WORD:
        for line in GLYPHS[char]:
            points = [((0.5 + x + stroke / 2 + u * (letter - stroke)) * scale,
                       (BODY_HEIGHT - (TEXT_BOTTOM + stroke / 2 + v * (TEXT_TOP - TEXT_BOTTOM - stroke)))
                       * scale) for u, v in line]
            draw.line(points, fill=255, width=round(stroke * scale), joint="curve")
            for px, py in (points[0], points[-1]):
                r = stroke * scale / 2
                draw.ellipse((px - r, py - r, px + r, py + r), fill=255)
        x += letter * 1.34
    return image, scale


def body_colour(x, y, mask, scale):
    """Colour at projected position x (-0.5..0.5) and height y."""
    for low, high in BANDS:
        if low <= y <= high:
            return BLUE
    dx, dy = x, y - LOGO_Y
    radius = math.hypot(dx, dy)
    opening = dx > 0 and abs(dy) < 0.038
    if radius <= 0.385:
        if radius > 0.345:
            return SHELL if opening else BLACK
        if radius > 0.245:
            return SHELL if opening else BLUE
        if radius > 0.215:
            return SHELL if opening else BLACK
        if 0.078 < radius <= 0.165:
            return SHELL if opening else BLACK
    if abs(y - (TEXT_BOTTOM + TEXT_TOP) / 2) < 0.2:
        u = min(mask.width - 1, max(0, int((x + 0.5) * scale)))
        v = min(mask.height - 1, max(0, int((BODY_HEIGHT - y) * scale)))
        if mask.getpixel((u, v)) > 127:
            return BLACK
    # A faint seam where the dome meets the barrel.
    if abs(y - DOME) < 0.008 or abs(y - (BODY_HEIGHT - DOME)) < 0.008:
        return tuple(round(c * 0.84) for c in SHELL)
    return SHELL


def build_texture():
    image = Image.new("RGBA", (TEX, TEX), SHELL + (255,))
    mask, scale = decal_mask()
    samples = 4
    for py in range(BODY_ROWS):
        for px in range(TEX):
            total = [0, 0, 0]
            for sy in range(samples):
                y = BODY_HEIGHT * (1 - (py + (sy + 0.5) / samples) / BODY_ROWS)
                for sx in range(samples):
                    # u = 0.25 faces +Z; the back half repeats the label.
                    angle = ((px + (sx + 0.5) / samples) / TEX - 0.25) * 2 * math.pi
                    if math.cos(angle) < 0:
                        angle += math.pi
                    colour = body_colour(math.sin(angle) / 2, y, mask, scale)
                    total = [t + c for t, c in zip(total, colour)]
            image.putpixel((px, py), tuple(round(t / samples ** 2) for t in total) + (255,))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 232, 31, TEX - 1), fill=STEM + (255,))
    draw.rectangle((32, 232, 63, TEX - 1), fill=CAP + (255,))
    path = ASSETS / "textures/item/capsule.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def body_profile():
    """(height, radius, normal up-component, normal out-component) from bottom to top."""
    rings = []
    steps = 7
    for top in (False, True):
        for i in range(steps + 1):
            t = (i if top else steps - i) / steps * math.pi / 2
            radius = 0.5 * math.cos(t)
            rise = DOME * math.sin(t)
            height = BODY_HEIGHT - DOME + rise if top else DOME - rise
            up = math.sin(t) / DOME * (1 if top else -1)
            out = math.cos(t) / 0.5
            length = math.hypot(up, out)
            rings.append((height, radius, up / length, out / length))
    return rings


class Mesh:
    def __init__(self, unit):
        self.unit = unit  # blocks per diameter
        self.lines = ["mtllib capsule.mtl", "usemtl capsule"]
        self.count = 0

    def face(self, corners):
        """corners: (angle, height, radius, normal_up, normal_out, u, v), anticlockwise from outside."""
        refs = []
        for angle, height, radius, up, out, u, v in corners:
            x = 0.5 + math.sin(angle) * radius * self.unit
            z = 0.5 + math.cos(angle) * radius * self.unit
            y = 0.5 + (height - CAP_TOP / 2) * self.unit
            self.count += 1
            self.lines.append(f"v {x:.5f} {y:.5f} {z:.5f}")
            self.lines.append(f"vt {u:.5f} {v:.5f}")
            self.lines.append(f"vn {math.sin(angle) * out:.4f} {up:.4f} {math.cos(angle) * out:.4f}")
            refs.append(f"{self.count}/{self.count}/{self.count}")
        self.lines.append("f " + " ".join(refs))

    def band(self, low, high, uv):
        """One ring of quads between two profile rings; uv(segment, height) gives texture coordinates."""
        for i in range(SEGMENTS):
            a, b = (j / SEGMENTS * 2 * math.pi - math.pi / 2 for j in (i, i + 1))
            self.face([(a, *low, *uv(i, low[0])), (b, *low, *uv(i + 1, low[0])),
                       (b, *high, *uv(i + 1, high[0])), (a, *high, *uv(i, high[0]))])

    def save(self, path):
        path.write_text("\n".join(self.lines) + "\n")


def body_mesh(unit):
    mesh = Mesh(unit)
    # The texture starts a quarter turn before the front, matching the angles above.
    def uv(segment, height):
        return segment / SEGMENTS, (1 - height / BODY_HEIGHT) * BODY_ROWS / TEX

    rings = body_profile()
    for low, high in zip(rings, rings[1:]):
        mesh.band(low, high, uv)
    return mesh


def button_mesh(unit, pressed):
    mesh = Mesh(unit)
    drop = PRESS_TRAVEL * pressed

    def swatch(position):
        u, v = position[0] / TEX, position[1] / TEX
        return lambda segment, height: (u, v)

    # The stem reaches down inside the dome, so pressing never leaves a gap.
    stem_low, stem_high = BODY_HEIGHT - 0.3 - drop, CAP_BOTTOM - drop
    mesh.band((stem_low, STEM_RADIUS, 0, 1), (stem_high, STEM_RADIUS, 0, 1), swatch(STEM_SWATCH))

    low, high = CAP_BOTTOM - drop, CAP_TOP - drop
    inner = CAP_RADIUS - BEVEL
    cap = swatch(CAP_SWATCH)
    mesh.band((low, 0.0, -1, 0), (low, CAP_RADIUS, -1, 0), cap)
    mesh.band((low, CAP_RADIUS, 0, 1), (high - BEVEL, CAP_RADIUS, 0, 1), cap)
    mesh.band((high - BEVEL, CAP_RADIUS, 0.707, 0.707), (high, inner, 0.707, 0.707), cap)
    mesh.band((high, inner, 1, 0), (high, 0.0, 1, 0), cap)
    return mesh


DISPLAY = {
    "gui": {"rotation": [0, 0, -45], "scale": [1.3, 1.3, 1.3]},
    "ground": {"translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
    "fixed": {"rotation": [0, 180, 0]},
    "thirdperson_righthand": {"translation": [0, 1.5, 0.5], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_lefthand": {"translation": [0, 1.5, 0.5], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, -10, 8], "translation": [0, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, -10, 8], "translation": [0, 2.5, 0], "scale": [0.6, 0.6, 0.6]},
}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def write_model(directory, name, mesh):
    mesh.save(directory / f"{name}.obj")
    write_json(directory / f"{name}.json", {
        "loader": "neoforge:obj",
        "model": f"dragonblocksuper:models/item/capsule/{name}.obj",
        "flip_v": False,
        "automatic_culling": False,
        "gui_light": "front",
        "textures": {"capsule": "dragonblocksuper:item/capsule", "particle": "#capsule"},
        "display": DISPLAY,
    })


def model(name):
    return {"type": "minecraft:model", "model": f"dragonblocksuper:item/capsule/{name}"}


def main():
    build_texture()
    directory = ASSETS / "models/item/capsule"
    directory.mkdir(parents=True, exist_ok=True)
    (directory / "capsule.mtl").write_text("newmtl capsule\nKd 1 1 1\nmap_Kd #capsule\n")
    for size, height in SIZES.items():
        unit = height / 16 / CAP_TOP
        write_model(directory, f"{size}_body", body_mesh(unit))
        for frame in range(PRESS_FRAMES):
            write_model(directory, f"{size}_button_{frame}", button_mesh(unit, frame / (PRESS_FRAMES - 1)))
        write_json(ASSETS / f"items/capsule_storage_{size}.json", {"model": {
            "type": "minecraft:composite",
            "models": [model(f"{size}_body"), {
                "type": "minecraft:range_dispatch",
                "property": "dragonblocksuper:capsule_press",
                "entries": [
                    {"threshold": 0.25, "model": model(f"{size}_button_1")},
                    {"threshold": 0.75, "model": model(f"{size}_button_2")},
                ],
                "fallback": model(f"{size}_button_0"),
            }],
        }})


if __name__ == "__main__":
    main()
