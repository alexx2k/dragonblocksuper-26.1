#!/usr/bin/env python3
"""Builds the scouter item models, textures, item definitions and recipes. Needs Pillow.
Run from anywhere: python3 tools/hair/build_scouter.py

Boxes are in skin pixels like the hair: x grows toward the wearer's left ear, height counts up from the neck and depth
grows toward the back (the face is at -4). The model is drawn at that size on the head.
"""
import json
import math
import pathlib

from PIL import Image

from build_looks import EYE_COLUMNS, EYE_LEFT, EYE_ROWS

ROOT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources"
ASSETS = ROOT / "assets/dragonblocksuper"
DATA = ROOT / "data/dragonblocksuper"
LENSES = {"green": (85, 240, 138), "blue": (92, 200, 255), "red": (255, 96, 86), "purple": (201, 138, 255),
          "yellow": (255, 216, 74)}
DYES = {"green": "lime_dye", "blue": "light_blue_dye", "red": "red_dye", "purple": "purple_dye", "yellow": "yellow_dye"}

LENS = (0.3, 4.7, 1.4, 5.7)  # x and height covered by the glass
LENS_DEPTH = -5.8

# The lens has to cover the whole eye area of every face (sixteen face pixels are eight skin pixels).
eye = (4 - (EYE_LEFT + EYE_COLUMNS) / 2, 4 - EYE_LEFT / 2, 8 - (EYE_ROWS.stop) / 2, 8 - EYE_ROWS.start / 2)
assert LENS[0] <= eye[0] and LENS[1] >= eye[1] and LENS[2] <= eye[2] and LENS[3] >= eye[3], (LENS, eye)

# x0, x1, h0, h1, d0, d1, texture patch
WHITE, DARK, GLOW, METAL = (0, 0), (8, 0), (0, 8), (8, 8)
CASING = [
    (4.6, 5.6, 1.6, 6.4, -1.6, 2.4, WHITE),     # ear piece, with cut corners
    (4.6, 5.6, 2.2, 5.8, -2.2, 3.0, WHITE),
    (5.6, 6.2, 2.2, 5.8, -1.4, 2.2, METAL),     # raised ring and its light
    (6.2, 6.5, 2.9, 5.1, -0.7, 1.5, GLOW),
    (5.0, 5.7, 3.0, 4.6, -5.4, -2.2, WHITE),    # arm to the front
    (5.7, 5.9, 3.5, 4.1, -4.8, -2.4, DARK),
    (4.5, 5.6, 1.9, 5.3, -6.1, -5.2, WHITE),    # clamp that holds the glass
    (4.4, 4.7, 2.8, 4.6, -6.2, -5.6, DARK),
    (4.9, 5.3, 6.4, 7.6, 0.6, 1.0, METAL),      # aerial
    (4.8, 5.4, 7.6, 8.1, 0.5, 1.1, GLOW),
]


def corner(x, h, d, right):
    return [round(8 + x if right else 8 - x, 3), round(h + 4, 3), round(8 + d, 3)]


def element(x0, x1, h0, h1, d0, d1, faces, right):
    a, b = corner(x0, h0, d0, right), corner(x1, h1, d1, right)
    return {"from": [min(p, q) for p, q in zip(a, b)], "to": [max(p, q) for p, q in zip(a, b)], "faces": faces}


def placed(right, rotation, scale, at=(0, 0, 0), left_hand=False):
    """A display transform that turns the model about its own middle. `rotation` is for a lens over the left eye."""
    rx, ry, rz = rotation
    if right:
        ry, rz = -ry, -rz
    # The middle of the boxes, measured from the middle of the model space.
    x, y, z = (3.4 if right else -3.4) * scale, 0.0, -1.7 * scale
    a, b = math.radians(rx), math.radians(ry)
    x, z = x * math.cos(b) + z * math.sin(b), -x * math.sin(b) + z * math.cos(b)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    move = [round(p - q, 2) for p, q in zip(at, (x, y, z))]
    if left_hand:
        # The game mirrors these three in the left hand.
        move[0], ry, rz = -move[0], -ry, -rz
    return {"rotation": [rx, ry, rz], "translation": move, "scale": [scale] * 3}


def model(right):
    elements = []
    for *box, (u, v) in CASING:
        faces = {}
        for side in ("north", "south", "east", "west", "up", "down"):
            row = {"up": 0, "down": 6}.get(side, 2)
            faces[side] = {"uv": [u + 0.5, v + row, u + 7.5, v + row + (1.5 if row != 2 else 3.5)], "texture": "#casing"}
        elements.append(element(*box, faces, right))
    # The picture's left edge is at the clamp. Seen from the front that is the viewer's right for a left lens.
    near, far = ([0, 0, 16, 16], [16, 0, 0, 16]) if right else ([16, 0, 0, 16], [0, 0, 16, 16])
    glass = {"north": {"uv": near, "texture": "#lens"}, "south": {"uv": far, "texture": "#lens"}}
    elements.append(element(LENS[0], LENS[1], LENS[2], LENS[3], LENS_DEPTH, LENS_DEPTH + 0.12, glass, right))
    return {
        "gui_light": "front",
        "textures": {"casing": "dragonblocksuper:item/scouter/casing", "particle": "#casing"},
        "elements": elements,
        "display": {
            "head": {"scale": [1.6, 1.6, 1.6]},
            # Turned so that both the glass and the ear piece show.
            "gui": placed(right, (14, 140, 0), 1.55),
            "fixed": placed(right, (0, -40, 0), 1.4),
            "ground": placed(right, (0, 0, 0), 0.8, (0, 2, 0)),
            "thirdperson_righthand": placed(right, (0, 180, 0), 0.7, (0, 3, 0)),
            "thirdperson_lefthand": placed(right, (0, 180, 0), 0.7, (0, 3, 0), left_hand=True),
            "firstperson_righthand": placed(right, (0, 130, 0), 0.6, (0, 4, 0)),
            "firstperson_lefthand": placed(right, (0, 130, 0), 0.6, (0, 4, 0), left_hand=True),
        },
    }


def shade(color, amount):
    return tuple(max(0, min(255, round(c * amount))) for c in color)


def casing(color):
    """Four 16 by 16 patches: casing, grille, light and metal. Lit from the top."""
    image = Image.new("RGBA", (32, 32))
    for (u, v), base in ((WHITE, (232, 235, 238)), (DARK, (52, 58, 74)), (GLOW, color), (METAL, (150, 160, 178))):
        for y in range(16):
            for x in range(16):
                light = 1.05 if y < 4 else 0.72 if y >= 12 else 1.0 - 0.18 * (y - 4) / 8
                if base == color:
                    light = 1.15 if y < 8 and 4 <= x < 9 else light + 0.05
                elif base == (52, 58, 74) and y % 4 == 0:
                    light *= 1.35
                elif y in (5, 6) and 2 <= x < 6:
                    light *= 1.06
                image.putpixel((u * 2 + x, v * 2 + y), shade(base, light) + (255,))
    return image


def glass(color):
    """Tinted see-through glass with cut corners, a bright rim and a slanted shine. The clamp is on the left."""
    image = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            cut = max(0, (x - 12) + max(3 - y, y - 12)) if x > 11 else 0
            if cut > 1 or x < 4 and min(y, 15 - y) < 2 - x // 2:
                continue
            rim = y in (0, 15) or x == 15 or cut == 1
            shine = 7 <= x + y <= 9 or x + y == 11
            alpha, light = (225, 1.0) if rim else (150, 1.25) if shine else (112, 0.95)
            image.putpixel((x, y), shade(color, light) + (alpha,))
    return image


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


if __name__ == "__main__":
    textures = ASSETS / "textures/item/scouter"
    textures.mkdir(parents=True, exist_ok=True)
    for side, right in (("left", False), ("right", True)):
        save(ASSETS / f"models/item/scouter/{side}.json", model(right))
    for name, color in LENSES.items():
        casing(color).save(textures / f"{name}_casing.png")
        glass(color).save(textures / f"{name}_lens.png")
        for side in ("left", "right"):
            save(ASSETS / f"models/item/scouter/{name}_{side}.json", {
                "parent": f"dragonblocksuper:item/scouter/{side}",
                "textures": {"casing": f"dragonblocksuper:item/scouter/{name}_casing",
                             "lens": f"dragonblocksuper:item/scouter/{name}_lens"}})
        side = lambda s: {"type": "minecraft:model", "model": f"dragonblocksuper:item/scouter/{name}_{s}"}
        save(ASSETS / f"items/{name}_scouter.json", {"model": {
            "type": "minecraft:condition", "property": "minecraft:has_component",
            "component": "dragonblocksuper:right_eye", "on_true": side("right"), "on_false": side("left")}})
        save(DATA / f"recipe/{name}_scouter.json", {
            "type": "minecraft:crafting_shaped", "category": "equipment",
            "pattern": ["DPP", "ICR", "I  "],
            "key": {"D": f"minecraft:{DYES[name]}", "P": "minecraft:glass_pane", "I": "minecraft:iron_ingot",
                    "C": "minecraft:compass", "R": "minecraft:redstone"},
            "result": {"id": f"dragonblocksuper:{name}_scouter"}})
        # A new lens colour for a scouter you already have. It keeps the side.
        save(DATA / f"recipe/{name}_scouter_dye.json", {
            "type": "minecraft:crafting_transmute", "category": "equipment", "group": "scouter_dye",
            "input": [f"dragonblocksuper:{other}_scouter" for other in LENSES if other != name],
            "material": f"minecraft:{DYES[name]}",
            "result": {"id": f"dragonblocksuper:{name}_scouter"}})
