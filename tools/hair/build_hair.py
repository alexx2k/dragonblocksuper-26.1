#!/usr/bin/env python3
"""Builds the player hair meshes and their pictures for the character creator. Needs numpy and Pillow.
Run from anywhere: python3 tools/hair/build_hair.py [sheet.png]   (the sheet shows every style from four sides)

Points are (x, height, depth) in skin pixels: x is screen-right when you face the player, height counts up from the
neck (the head is 0..8) and depth grows toward the back (the face is at -4). The skin's outer layer reaches 4.5
from the centre, so the scalp ends at 4.62 and starts inside the head. That leaves no gap with or without it.

Every style comes in four states: 0 normal, 1 Super Saiyan, 2 Super Saiyan 2 and 3 Super Saiyan 3. Transformed hair
keeps its shape but stands up. In the last one it grows into the same great mane for everyone, under their own bangs. Hair below the neck follows the body in game, so keep it behind the back: depth 3.4 or more.
Eyes and scouter lenses need a clear face, which check() enforces.
"""
import math
import pathlib
import struct
import sys

import numpy as np
from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/dragonblocksuper/models/entity/player"


def add(a, b): return tuple(p + q for p, q in zip(a, b))
def sub(a, b): return tuple(p - q for p, q in zip(a, b))
def mul(a, s): return tuple(p * s for p in a)
def cross(a, b): return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
def unit(a):
    length = math.sqrt(sum(p * p for p in a)) or 1.0
    return mul(a, 1.0 / length)


def solid(triangles):
    """Converts a closed shape to model space (blocks, y down) and winds it outward."""
    model = [[(x / 16, -h / 16, d / 16) for x, h, d in triangle] for triangle in triangles]
    volume = sum(sum(p * q for p, q in zip(a, cross(b, c))) for a, b, c in model)
    return [[a, c, b] for a, b, c in model] if volume < 0 else model


def box(x0, x1, h0, h1, d0, d1):
    p = [(x, h, d) for x in (x0, x1) for h in (h0, h1) for d in (d0, d1)]
    quads = ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3))
    return solid([[p[q[i] ] for i in tri] for q in quads for tri in ((0, 1, 2), (0, 2, 3))])


# While this is a list, every lock is noted in it: root, tip and triangles.
MADE = None


def lock(root, bend, tip, width, thick, flat=None):
    """A tapering blade along a curve from root to tip. `flat` is the direction its thickness faces."""
    rings = []
    for t, size in ((0.0, 0.85), (0.3, 1.0), (0.65, 0.62)):
        point = add(add(mul(root, (1 - t) ** 2), mul(bend, 2 * t * (1 - t))), mul(tip, t * t))
        tangent = unit(add(mul(sub(bend, root), 1 - t), mul(sub(tip, bend), t)))
        face = flat or ((0, 1, 0) if abs(tangent[2]) > 0.7 else (0, 0, 1))
        side = unit(cross(tangent, face))
        normal = unit(cross(side, tangent))
        rings.append([add(point, mul(side, width * size)), add(point, mul(normal, thick * size)),
                      add(point, mul(side, -width * size)), add(point, mul(normal, -thick * size))])
    triangles = [[rings[0][0], rings[0][1], rings[0][2]], [rings[0][0], rings[0][2], rings[0][3]]]
    for a, b in zip(rings, rings[1:]):
        for i in range(4):
            j = (i + 1) % 4
            triangles += [[a[i], b[i], b[j]], [a[i], b[j], a[j]]]
    for i in range(4):
        triangles.append([rings[-1][i], tip, rings[-1][(i + 1) % 4]])
    triangles = solid(triangles)
    if MADE is not None:
        MADE.append((root, tip, triangles))
    return triangles


def needle(root, tip, width, thick):
    return lock(root, mul(add(root, tip), 0.5), tip, width, thick)


def mirrored(x_root, *points, **kwargs):
    """The same lock on both sides of the head."""
    out = []
    for side in (-1, 1):
        flipped = [(side * x, h, d) for x, h, d in (x_root,) + points[:2]]
        out += lock(*flipped, *points[2:], **kwargs)
    return out


def scalp():
    mesh = box(-4.62, 4.62, 7.0, 8.62, -4.62, 4.62)        # crown, hairline on the top pixel of the face
    mesh += box(-4.62, 4.62, 2.0, 7.0, 3.8, 4.62)          # back
    for side in (-1, 1):
        x = sorted((side * 3.8, side * 4.62))
        mesh += box(*x, 3.6, 7.0, -0.6, 3.8)               # behind the ears
        mesh += box(*x, 5.6, 7.0, -4.62, -0.6)             # temples
    # Ragged lower edges, so the scalp never reads as a helmet.
    for x in (-3.0, 0.0, 3.0):
        mesh += lock((x, 3.2, 4.25), (x * 1.05, 1.8, 4.8), (x * 1.2, 0.2, 4.7), 1.6, 0.55)
    mesh += mirrored((4.2, 4.6, 1.4), (4.8, 3.4, 1.8), (4.8, 1.8, 2.6), 1.3, 0.55, flat=(1, 0, 0))
    mesh += mirrored((4.2, 6.3, -2.4), (4.9, 4.8, -2.8), (4.6, 2.8, -3.2), 0.9, 0.5, flat=(1, 0, 0))
    # Swept-back locks over the temples hide the flat faces.
    mesh += mirrored((4.3, 8.0, -3.8), (5.5, 7.6, -1.0), (5.2, 4.9, 1.0), 1.5, 0.55, flat=(1, 0, 0))
    mesh += mirrored((4.3, 8.6, -1.0), (5.6, 8.0, 2.0), (5.4, 5.6, 4.6), 1.5, 0.6, flat=(1, 0, 0))
    return mesh


def base():
    """Wide and lopsided: long heavy locks thrown out to the sides, short bangs."""
    m = scalp()
    # Viewer's left
    m += lock((-1.8, 7.6, 0.2), (-5.5, 13.0, 0.0), (-11.0, 13.2, 0.0), 2.6, 1.7)
    m += lock((-3.2, 6.8, 0.8), (-7.5, 8.8, 0.8), (-12.5, 6.8, 0.8), 2.2, 1.5)
    m += lock((-3.6, 5.2, 1.6), (-7.0, 5.0, 1.8), (-10.0, 2.4, 1.8), 1.7, 1.2)
    # Crown
    m += lock((-0.2, 7.8, -0.4), (-0.6, 13.5, -0.4), (-5.0, 15.6, -0.4), 2.7, 1.8)
    m += lock((1.8, 7.8, 0.8), (4.0, 11.5, 0.8), (3.2, 14.4, 0.8), 2.1, 1.5)
    # Viewer's right
    m += lock((2.8, 7.2, -0.2), (6.8, 10.8, -0.2), (12.0, 9.8, -0.2), 2.5, 1.6)
    m += lock((3.6, 5.8, 1.2), (7.2, 6.6, 1.4), (10.8, 4.6, 1.4), 1.9, 1.3)
    m += lock((3.6, 4.6, 2.0), (6.4, 3.6, 2.4), (7.8, 1.2, 2.4), 1.4, 1.0)
    # Back
    m += lock((0.0, 7.4, 2.4), (0.0, 11.0, 6.0), (-1.2, 11.0, 10.0), 2.8, 1.9)
    m += lock((-2.4, 6.0, 3.4), (-4.8, 6.4, 7.0), (-7.6, 4.4, 8.8), 2.2, 1.5)
    m += lock((2.4, 6.0, 3.4), (5.0, 7.0, 7.0), (7.8, 5.8, 8.8), 2.2, 1.5)
    m += lock((0.0, 4.8, 3.8), (0.0, 4.2, 8.0), (0.4, 1.2, 9.2), 2.4, 1.6)
    m += mirrored((2.0, 3.4, 3.8), (2.8, 2.2, 6.0), (4.0, 0.0, 6.4), 1.6, 1.0)
    # Bangs
    m += lock((0.0, 8.8, -3.9), (1.2, 8.4, -6.0), (2.6, 4.3, -5.0), 2.0, 0.75)
    m += lock((-1.6, 8.8, -3.9), (-3.4, 8.2, -5.8), (-4.2, 4.6, -4.95), 1.9, 0.7)
    m += lock((2.4, 8.6, -3.9), (4.4, 8.0, -5.5), (5.6, 5.0, -4.8), 1.5, 0.6)
    m += lock((-0.4, 8.6, -4.0), (-0.6, 7.6, -5.6), (-1.6, 5.2, -5.0), 1.2, 0.5)
    return m


def super_saiyan():
    """A few broad flames swept upward and back, with heavy curling bangs."""
    m = scalp()
    m += lock((0.6, 7.4, 0.0), (-1.6, 14.0, -0.2), (4.2, 19.6, 1.2), 3.5, 2.5)
    m += lock((-2.0, 7.4, 0.2), (-5.2, 12.0, 0.2), (-3.4, 17.0, 1.4), 2.8, 2.0)
    m += lock((2.6, 7.2, 0.6), (6.2, 10.0, 0.6), (7.4, 15.2, 1.4), 2.5, 1.8)
    m += lock((-3.2, 6.6, 0.2), (-7.2, 8.6, 0.2), (-7.4, 13.4, 0.8), 2.1, 1.5)
    m += lock((-3.6, 5.2, 1.2), (-6.6, 5.6, 1.4), (-8.8, 8.4, 1.4), 1.6, 1.1)
    m += lock((3.6, 5.2, 1.2), (6.8, 5.8, 1.4), (9.2, 8.6, 1.4), 1.7, 1.1)
    m += mirrored((4.0, 4.2, 1.8), (6.2, 3.2, 1.8), (7.8, 4.6, 1.8), 1.2, 0.8)
    m += lock((0.0, 7.4, 2.4), (0.0, 13.0, 5.0), (0.4, 16.0, 8.6), 3.4, 2.4)
    m += mirrored((2.4, 6.0, 3.2), (4.2, 8.4, 6.6), (5.0, 12.8, 7.6), 2.5, 1.7)
    m += lock((0.0, 4.6, 3.8), (0.0, 5.0, 7.6), (0.0, 9.0, 9.8), 2.5, 1.7)
    m += mirrored((2.0, 3.0, 3.8), (2.8, 2.4, 6.0), (3.8, 4.0, 7.8), 1.6, 1.0)
    # Bangs
    m += lock((0.2, 9.2, -3.6), (-3.2, 11.0, -6.6), (-2.6, 4.2, -5.2), 2.6, 1.1)
    m += lock((1.8, 9.0, -3.6), (4.6, 10.2, -6.0), (5.2, 4.8, -5.0), 2.2, 0.95)
    m += lock((1.0, 8.8, -3.8), (1.4, 9.4, -5.8), (0.4, 5.6, -5.1), 1.3, 0.6)
    return m


def super_saiyan_2():
    """Many thin, straight needles and one long strand down the middle of the face."""
    m = scalp()
    for root, tip, width in (
            ((0.0, 7.4, 0.0), (1.0, 20.6, 0.2), 1.8), ((-1.8, 7.4, -1.0), (-4.8, 17.6, -1.2), 1.6),
            ((2.0, 7.4, -1.0), (5.4, 18.2, -0.6), 1.6), ((-3.0, 6.8, 0.0), (-8.2, 14.0, 0.0), 1.4),
            ((3.0, 6.8, 0.0), (8.8, 13.4, 0.2), 1.4), ((-3.4, 5.6, 0.6), (-8.6, 9.0, 0.8), 1.1),
            ((3.4, 5.6, 0.6), (9.2, 9.6, 0.8), 1.1), ((-1.0, 7.4, 1.4), (-2.2, 19.0, 3.4), 1.7),
            ((1.2, 7.4, 1.4), (3.8, 17.4, 4.4), 1.6), ((-2.8, 6.8, 2.0), (-6.4, 15.4, 5.4), 1.5),
            ((2.8, 6.8, 2.0), (7.0, 14.2, 5.4), 1.5), ((0.0, 7.0, 2.8), (0.0, 16.0, 8.4), 2.0),
            ((-2.4, 5.6, 3.8), (-5.4, 11.0, 9.4), 1.6), ((2.4, 5.6, 3.8), (5.4, 11.4, 9.4), 1.6),
            ((0.0, 4.8, 3.8), (0.0, 8.8, 10.4), 1.7), ((-2.0, 3.4, 3.8), (-3.6, 4.6, 8.2), 1.2),
            ((2.0, 3.4, 3.8), (3.6, 4.6, 8.2), 1.2),
            # Upright crown at the front
            ((-2.4, 7.8, -3.0), (-4.6, 13.6, -4.6), 1.2), ((0.0, 8.0, -3.0), (-1.2, 15.2, -4.6), 1.4),
            ((2.4, 7.8, -3.0), (4.2, 14.2, -4.6), 1.2)):
        m += needle(root, tip, width, width * 0.7)
    # The single forelock, and two short points beside it
    m += lock((0.2, 9.0, -3.8), (3.2, 10.4, -6.8), (0.6, 2.6, -4.95), 1.25, 0.6)
    m += lock((-1.8, 8.6, -3.8), (-3.4, 9.0, -5.8), (-4.0, 5.0, -5.0), 1.1, 0.5)
    m += lock((2.6, 8.4, -3.8), (4.2, 8.8, -5.6), (4.8, 4.9, -4.9), 1.1, 0.5)
    return m


def grow(state, root, bend, tip, width, thick, flat=None, lift=1.0):
    """A lock that stands up more in each Super Saiyan state. `lift` says how strongly it reacts."""
    if state and lift:
        out = sub(tip, root)
        length = math.sqrt(sum(p * p for p in out)) * (1.06 + 0.10 * state)
        amount = min(1.0, lift * (0.55 + 0.25 * state))
        risen = unit(add(unit(out), (0, 0.75 + 0.35 * state, 0)))
        target = add(root, mul(risen, length))
        middle = add(add(root, mul(risen, length * 0.5)), mul(sub(bend, mul(add(root, tip), 0.5)), 0.6))
        tip = add(mul(tip, 1 - amount), mul(target, amount))
        bend = add(mul(bend, 1 - amount), mul(middle, amount))
        if state == 2:
            width, thick = width * 0.84, thick * 0.9
    return lock(root, bend, tip, width, thick, flat)


def pair(state, root, bend, tip, width, thick, flat=None, lift=1.0):
    """The same lock on both sides of the head."""
    return [t for side in (-1, 1) for t in
            grow(state, *((side * x, h, d) for x, h, d in (root, bend, tip)), width, thick, flat, lift)]


def vegeta(s):
    """A tall flame straight up, a bare forehead and a widow's peak."""
    m = scalp()
    m += grow(s, (0.0, 7.2, -0.6), (0.2, 14.0, -1.6), (0.4, 21.0, 0.6), 3.3, 2.4, lift=0.4)
    m += pair(s, (2.0, 7.2, -1.2), (3.4, 13.0, -2.0), (3.8, 18.8, -0.4), 2.6, 1.9, lift=0.5)
    m += pair(s, (3.0, 7.0, -0.2), (6.0, 10.6, -0.6), (7.2, 16.0, 0.6), 2.3, 1.7, lift=0.5)
    m += pair(s, (3.6, 5.8, 0.8), (7.0, 7.6, 0.8), (8.6, 12.2, 1.6), 1.8, 1.3, lift=0.6)
    m += pair(s, (3.7, 4.6, 1.8), (6.0, 5.0, 2.4), (7.6, 8.0, 3.2), 1.4, 1.0, lift=0.6)
    m += grow(s, (0.0, 7.4, 2.0), (0.0, 14.0, 3.6), (0.0, 18.8, 5.4), 3.2, 2.2, lift=0.5)
    m += pair(s, (2.2, 6.6, 2.8), (4.2, 10.4, 5.0), (5.4, 15.2, 5.6), 2.4, 1.7, lift=0.5)
    m += pair(s, (1.8, 5.0, 3.6), (3.2, 6.6, 6.8), (4.2, 10.4, 8.4), 2.1, 1.4, lift=0.6)
    m += grow(s, (0.0, 5.2, 3.8), (0.0, 7.0, 7.4), (0.0, 12.4, 9.0), 2.4, 1.6, lift=0.6)
    m += pair(s, (1.8, 3.2, 3.8), (2.6, 2.8, 5.8), (3.4, 4.8, 7.4), 1.5, 0.9, lift=0.5)
    # The front of the flame, and the peak
    m += grow(s, (0.0, 8.0, -3.6), (0.0, 11.6, -5.4), (0.0, 16.4, -3.4), 2.0, 1.2, lift=0.3)
    m += pair(s, (2.2, 8.0, -3.6), (3.2, 10.8, -5.2), (3.4, 14.8, -3.6), 1.8, 1.1, lift=0.3)
    m += lock((0.0, 9.0, -4.2), (0.0, 7.6, -5.0), (0.0, 5.6, -4.75), 1.7, 0.5)
    m += pair(0, (2.6, 8.6, -4.2), (3.4, 7.6, -4.9), (4.3, 6.0, -4.75), 1.1, 0.4)
    return m


def raditz(s):
    """A wild crown over a mane that hangs to the hips."""
    m = scalp()
    m += grow(s, (0.0, 7.6, -0.4), (-0.6, 12.0, -0.4), (-2.0, 15.4, 1.6), 2.8, 1.9)
    m += pair(s, (2.0, 7.6, 0.0), (4.6, 11.0, 0.0), (6.0, 13.4, 1.6), 2.4, 1.7)
    m += pair(s, (3.2, 6.6, 0.8), (6.8, 8.4, 1.0), (9.6, 8.0, 2.4), 2.1, 1.5)
    m += pair(s, (3.6, 5.0, 1.8), (6.8, 5.2, 2.8), (9.4, 2.4, 4.4), 1.9, 1.3, lift=0.7)
    m += grow(s, (0.0, 7.2, 2.4), (0.0, 11.4, 5.4), (0.6, 12.0, 9.8), 2.9, 2.0)
    m += pair(s, (2.4, 6.4, 3.0), (4.6, 7.4, 6.6), (7.2, 5.4, 9.2), 2.4, 1.7, lift=0.7)
    # The mane, in three layers
    m += grow(s, (0.0, 6.0, 3.6), (0.0, 1.0, 10.4), (-0.4, -15.5, 7.0), 3.6, 2.2, lift=0.10)
    m += pair(s, (2.0, 5.4, 3.6), (4.6, 0.0, 9.6), (3.4, -13.0, 7.4), 3.0, 2.0, lift=0.12)
    m += pair(s, (3.0, 4.0, 3.4), (6.6, -1.0, 7.4), (6.0, -8.6, 7.6), 2.4, 1.6, lift=0.18)
    m += pair(s, (1.4, 3.0, 4.0), (2.4, -4.0, 6.4), (1.8, -12.0, 5.2), 2.6, 1.3, lift=0.06)
    m += pair(s, (2.8, 6.0, 3.6), (6.4, 3.4, 8.8), (8.0, -3.4, 9.0), 2.2, 1.5, lift=0.25)
    # Bangs
    m += grow(s, (0.6, 8.8, -3.9), (2.0, 8.8, -5.9), (2.2, 4.8, -5.0), 1.5, 0.6, lift=0.05)
    m += grow(s, (-1.4, 8.8, -3.9), (-3.0, 8.6, -5.7), (-3.4, 5.0, -5.0), 1.7, 0.65, lift=0.05)
    m += pair(0, (3.0, 8.4, -3.8), (4.8, 7.8, -5.2), (5.2, 4.4, -4.7), 1.2, 0.5)
    return m


def gohan(s):
    """Short, neat spikes and one loose bang."""
    m = scalp()
    for root, tip, w in (((0.0, 7.6, -1.4), (0.4, 15.0, -2.0), 1.9), ((0.0, 7.6, 1.2), (-0.4, 14.6, 2.8), 2.0)):
        m += grow(s, root, mul(add(root, tip), 0.5), tip, w, w * 0.75, lift=0.6)
    for root, tip, w in (((1.9, 7.6, -1.6), (4.0, 13.8, -2.2), 1.7), ((3.0, 7.0, -0.2), (6.8, 11.8, -0.2), 1.6),
                         ((3.5, 6.0, 0.8), (7.6, 8.8, 1.2), 1.4), ((2.2, 7.2, 1.6), (4.8, 13.2, 3.4), 1.8),
                         ((2.6, 6.2, 3.0), (5.4, 9.6, 6.6), 1.7), ((1.8, 4.6, 3.8), (3.8, 5.8, 7.8), 1.6),
                         ((3.7, 4.8, 1.8), (6.6, 5.6, 2.8), 1.1), ((1.6, 3.0, 3.9), (2.8, 2.6, 6.4), 1.3),
                         ((1.4, 8.0, -3.2), (2.4, 12.4, -4.6), 1.4), ((3.2, 7.8, -3.0), (5.4, 11.2, -3.8), 1.2)):
        m += pair(s, root, mul(add(root, tip), 0.5), tip, w, w * 0.75, lift=0.7)
    m += grow(s, (0.0, 6.8, 3.0), (0.0, 9.6, 5.4), (0.0, 11.6, 7.6), 2.0, 1.5, lift=0.7)
    m += grow(s, (0.0, 4.4, 3.9), (0.0, 5.0, 6.4), (0.0, 5.8, 8.6), 1.8, 1.2, lift=0.7)
    m += lock((-0.6, 8.8, -3.8), (-3.0, 10.0, -6.2), (-1.7, 4.6, -5.0), 1.2, 0.55)
    m += lock((2.4, 8.6, -4.0), (3.6, 8.0, -5.2), (4.2, 5.8, -4.8), 1.1, 0.45)
    m += lock((-3.2, 8.6, -4.0), (-4.2, 7.8, -5.0), (-4.6, 5.8, -4.7), 0.9, 0.4)
    return m


def vegito(s):
    """Swept straight up and back, with two bangs that frame the forehead."""
    m = scalp()
    m += grow(s, (0.4, 7.2, -0.8), (-1.0, 13.0, -1.6), (1.6, 19.2, 1.6), 3.1, 2.2, lift=0.5)
    m += grow(s, (-2.0, 7.2, -0.6), (-4.4, 12.0, -1.0), (-3.0, 17.0, 1.4), 2.6, 1.8, lift=0.5)
    m += grow(s, (2.4, 7.2, -0.4), (5.0, 11.4, -0.8), (5.4, 16.0, 1.6), 2.5, 1.8, lift=0.5)
    m += pair(s, (3.4, 6.2, 0.6), (7.2, 8.2, 0.8), (8.0, 12.6, 2.4), 2.0, 1.4, lift=0.6)
    m += pair(s, (3.7, 4.8, 1.8), (6.4, 5.0, 2.4), (8.2, 7.4, 3.6), 1.5, 1.0, lift=0.6)
    m += grow(s, (0.0, 7.2, 2.4), (0.0, 12.4, 5.0), (-0.4, 15.4, 8.2), 3.0, 2.1, lift=0.6)
    m += pair(s, (2.3, 6.2, 3.2), (4.4, 8.6, 6.4), (5.6, 11.8, 8.2), 2.3, 1.6, lift=0.6)
    m += grow(s, (0.0, 4.8, 3.8), (0.0, 5.4, 7.6), (0.0, 8.0, 10.0), 2.3, 1.5, lift=0.6)
    m += pair(s, (1.9, 3.2, 3.8), (2.8, 2.4, 6.2), (3.8, 3.4, 8.0), 1.5, 1.0, lift=0.5)
    # A wave on the hairline, then the two bangs
    m += grow(s, (0.0, 8.2, -3.6), (0.8, 11.2, -5.6), (2.2, 14.0, -3.4), 2.1, 1.1, lift=0.3)
    m += lock((-1.0, 9.4, -3.6), (-4.4, 11.4, -6.4), (-3.9, 4.4, -5.1), 1.7, 0.75)
    m += lock((1.4, 9.4, -3.6), (4.8, 11.0, -6.2), (4.3, 4.6, -5.1), 1.6, 0.75)
    return m


def broly(s):
    """Heavy shoulder-length hair, untamed."""
    m = scalp()
    m += grow(s, (0.0, 7.6, 0.0), (-1.4, 11.4, -0.4), (-4.6, 13.0, 1.4), 2.8, 1.9)
    m += grow(s, (1.8, 7.6, 0.2), (3.8, 11.2, 0.0), (6.6, 12.0, 1.4), 2.5, 1.8)
    m += grow(s, (0.2, 7.6, 2.0), (0.6, 12.0, 3.6), (2.0, 13.4, 6.4), 2.8, 1.9)
    m += pair(s, (3.2, 6.8, 0.8), (7.4, 7.6, 0.8), (9.2, 4.2, 2.2), 2.4, 1.6)
    m += pair(s, (3.7, 5.2, 2.0), (6.8, 3.6, 3.0), (8.0, -1.6, 4.6), 2.0, 1.3, lift=0.6)
    m += pair(s, (2.4, 6.4, 3.2), (5.4, 6.6, 7.4), (8.0, 2.2, 8.8), 2.5, 1.7, lift=0.6)
    m += grow(s, (0.0, 6.4, 3.4), (0.0, 7.0, 9.4), (-0.6, 1.0, 11.0), 3.0, 2.0, lift=0.6)
    m += grow(s, (0.0, 4.0, 3.8), (0.0, 0.0, 9.0), (0.4, -7.6, 7.2), 3.0, 1.9, lift=0.2)
    m += pair(s, (2.2, 4.2, 3.8), (5.0, 0.0, 7.6), (4.8, -5.8, 6.8), 2.6, 1.6, lift=0.25)
    m += lock((0.4, 9.0, -3.8), (2.8, 9.0, -6.0), (2.9, 4.4, -5.0), 1.6, 0.7)
    m += lock((-1.4, 9.0, -3.8), (-3.8, 8.8, -5.9), (-3.8, 4.3, -5.0), 1.7, 0.7)
    m += lock((-0.4, 8.8, -4.0), (-0.4, 8.0, -5.6), (-0.7, 4.9, -5.0), 1.1, 0.5)
    m += pair(0, (3.6, 8.2, -3.4), (5.8, 6.8, -4.4), (5.4, 0.6, -3.9), 1.3, 0.6)
    return m


def caulifla(s):
    """A big shock of hair blown up and to one side."""
    m = scalp()
    for root, bend, tip, w in (
            ((-1.0, 7.6, -0.6), (-1.0, 13.0, -1.4), (4.0, 18.4, 0.0), 3.0), ((-2.8, 7.2, -0.2), (-4.6, 12.0, -0.6), (-1.6, 17.4, 0.4), 2.6),
            ((1.8, 7.4, -0.4), (4.4, 11.6, -0.8), (9.0, 14.8, 0.4), 2.7), ((3.2, 6.6, 0.4), (7.0, 8.8, 0.2), (11.2, 10.0, 1.0), 2.2),
            ((-3.4, 6.2, 0.6), (-7.0, 8.4, 0.6), (-7.0, 13.4, 1.4), 2.0), ((-3.6, 5.0, 1.6), (-6.6, 5.4, 1.8), (-9.0, 7.6, 2.4), 1.6),
            ((3.7, 5.0, 1.6), (6.6, 5.4, 1.8), (9.6, 5.4, 2.4), 1.6), ((0.0, 7.4, 2.2), (0.4, 12.6, 4.6), (2.6, 16.0, 7.6), 2.9),
            ((-2.4, 6.4, 3.0), (-4.6, 9.4, 6.2), (-4.8, 13.4, 7.6), 2.3), ((2.4, 6.4, 3.0), (5.2, 8.6, 6.2), (8.0, 10.8, 7.8), 2.3),
            ((0.0, 5.0, 3.8), (0.4, 5.8, 7.6), (1.4, 8.4, 9.8), 2.3), ((-1.9, 3.4, 3.8), (-2.8, 2.6, 6.2), (-4.0, 3.4, 7.8), 1.5),
            ((1.9, 3.4, 3.8), (2.8, 2.6, 6.2), (4.4, 3.0, 7.8), 1.5)):
        m += grow(s, root, bend, tip, w, w * 0.7, lift=0.55)
    m += lock((-1.8, 9.2, -3.6), (0.8, 12.6, -6.4), (4.4, 8.8, -5.6), 2.0, 0.9)
    m += lock((-2.2, 8.8, -3.8), (-4.0, 9.4, -5.6), (-4.4, 5.0, -4.9), 1.4, 0.6)
    m += lock((0.6, 8.8, -4.0), (1.2, 8.6, -5.4), (3.0, 5.2, -5.0), 1.3, 0.5)
    m += pair(0, (4.0, 7.6, -3.0), (5.4, 6.4, -3.8), (5.0, 2.6, -3.9), 1.0, 0.5)
    return m


def cap(front=7.4):
    """Smooth hair for the straight styles: rounded where the ragged scalp is flat."""
    m = scalp()
    for x in (-3.0, 0.0, 3.0):
        m += lock((x * 0.5, 9.2, -3.6), (x * 1.1, 10.4, 0.6), (x * 1.2, 7.2, 5.6), 2.5, 0.9, flat=(0, 1, 0))
    return m


def surge(s):
    """What smooth hair does when it transforms: a full crown swept up and back. Nothing in the normal state."""
    m = []
    if s:
        m += grow(s, (0.4, 7.4, -1.6), (-1.2, 11.6, -2.6), (1.8, 15.8, 0.4), 2.9, 1.9, lift=0.4)
        m += grow(s, (-2.2, 7.4, -1.4), (-4.4, 10.8, -2.0), (-3.4, 14.2, 0.6), 2.4, 1.6, lift=0.4)
        m += grow(s, (2.4, 7.4, -1.2), (4.8, 10.4, -1.8), (5.4, 13.2, 0.8), 2.3, 1.6, lift=0.4)
        m += pair(s, (3.4, 6.8, 0.4), (6.4, 8.6, 0.4), (7.6, 10.8, 2.0), 1.9, 1.3, lift=0.4)
        m += grow(s, (0.0, 7.2, 1.8), (0.0, 11.8, 4.0), (-0.6, 14.4, 6.4), 2.9, 2.0, lift=0.4)
        m += pair(s, (2.2, 6.8, 2.6), (4.2, 9.4, 5.2), (5.4, 11.6, 6.8), 2.4, 1.6, lift=0.4)
        m += grow(s, (0.0, 5.4, 3.7), (0.0, 7.2, 6.8), (0.0, 9.4, 8.8), 2.4, 1.6, lift=0.5)
        m += pair(s, (1.9, 4.4, 3.8), (3.2, 5.0, 6.2), (4.4, 6.8, 7.6), 1.9, 1.2, lift=0.5)
    return m


def kale(s):
    """Tied high at the back, with loose strands beside the face."""
    m = cap()
    m += box(-1.5, 1.5, 7.2, 9.4, 4.2, 6.2)
    for root, bend, tip, w, lift in (
            ((0.0, 8.4, 5.4), (0.0, 13.0, 9.4), (0.0, 6.0, 14.4), 2.4, 0.7), ((-0.8, 8.4, 5.6), (-3.8, 11.0, 9.6), (-5.0, 4.0, 11.6), 2.1, 0.6),
            ((0.8, 8.4, 5.6), (3.8, 11.0, 9.6), (5.0, 4.0, 11.6), 2.1, 0.6), ((0.0, 7.8, 5.8), (0.0, 5.0, 11.0), (0.0, -5.0, 10.4), 2.6, 0.35),
            ((-0.6, 7.8, 5.8), (-2.6, 6.0, 10.4), (-2.8, -2.0, 10.4), 2.1, 0.4), ((0.6, 7.8, 5.8), (2.6, 6.0, 10.4), (2.8, -2.0, 10.4), 2.1, 0.4)):
        m += grow(s, root, bend, tip, w, w * 0.7, lift=lift)
    m += pair(s, (2.6, 8.8, -3.4), (5.6, 9.4, -5.6), (4.9, 1.8, -4.7), 1.3, 0.6, lift=0.08)
    m += lock((0.8, 9.0, -3.8), (-1.6, 9.4, -5.8), (-2.8, 4.9, -5.0), 1.5, 0.6)
    m += lock((0.8, 9.0, -3.8), (2.4, 9.0, -5.6), (3.0, 5.2, -5.0), 1.2, 0.5)
    m += surge(s)
    return m


def curtain(m, s, length, spread, lift):
    """Straight hair down the sides and back. Reaches `length` above the neck."""
    for d, reach in ((-3.2, 0.6), (-1.0, 0.2), (1.2, 0.0), (3.2, 0.0)):
        m += pair(s, (3.4, 8.8, d * 0.7), (5.9, 8.6, d), (4.9 + spread, length + reach, d * 1.05), 1.6, 0.6,
                  flat=(1, 0, 0), lift=lift)
    for x in (-3.4, -1.2, 1.2, 3.4):
        m += grow(s, (x * 0.7, 8.8, 2.6), (x * 1.1, 8.2, 6.6), (x * 1.2, length - 0.2, 5.0 + spread), 1.7, 0.7,
                  flat=(0, 0, 1), lift=lift * 0.25)
    return m


def trunks(s):
    """Parted in the middle, falling to the cheeks."""
    m = curtain(cap(), s, 2.0, 0.2, 0.55)
    m += pair(s, (0.3, 9.4, -3.4), (3.2, 10.4, -6.6), (4.3, 3.6, -5.0), 1.6, 0.65, lift=0.18)
    m += pair(s, (1.4, 9.4, -2.6), (5.0, 9.6, -5.4), (5.2, 2.4, -4.3), 1.6, 0.65, lift=0.15)
    m += pair(s, (0.8, 9.0, 0.4), (2.6, 11.4, 1.0), (4.6, 10.4, 3.2), 1.8, 0.8, lift=1.0)
    m += surge(s)
    return m


def android(s):
    """A straight bob with a side part."""
    m = curtain(cap(), s, 0.9, 0.3, 0.35)
    m += lock((-1.6, 9.4, -3.4), (2.4, 11.0, -6.4), (4.4, 3.4, -5.0), 1.7, 0.65)
    m += lock((-1.4, 9.4, -3.0), (4.6, 10.6, -5.6), (5.2, 1.4, -4.4), 1.7, 0.65)
    m += lock((-1.8, 9.2, -3.6), (-4.0, 9.4, -5.6), (-4.4, 3.2, -4.9), 1.2, 0.55)
    m += lock((-2.4, 9.2, -2.6), (-5.4, 9.0, -4.4), (-5.2, 1.4, -4.2), 1.5, 0.6)
    m += surge(s)
    return m


def videl(s):
    """A fringe and two bunches tied at the neck."""
    m = cap()
    for side in (-1, 1):
        x = sorted((side * 4.4, side * 5.8))
        m += box(*x, 1.6, 3.0, 2.6, 4.0)
        m += grow(s, (side * 5.0, 2.4, 3.4), (side * 7.4, 1.4, 4.6), (side * 5.6, -5.4, 4.8), 1.6, 1.2, lift=0.35)
        m += grow(s, (side * 5.0, 2.4, 3.6), (side * 6.0, 0.0, 6.4), (side * 4.4, -4.0, 5.6), 1.4, 1.0, lift=0.35)
    for x, tip, h in ((-3.0, -3.9, 4.7), (-1.0, -1.3, 5.0), (1.0, 1.5, 5.0), (3.0, 4.0, 4.7)):
        m += lock((x * 0.8, 9.2, -3.6), (x * 1.2, 9.0, -5.9), (tip, h, -5.0), 1.35, 0.55)
    m += pair(0, (4.0, 8.2, -3.0), (5.6, 7.0, -4.0), (5.0, 2.2, -3.9), 1.0, 0.5)
    m += surge(s)
    return m


def mane():
    """Super Saiyan 3: a bare brow, spikes thrown back over the crown, and a heavy mane down to the thighs."""
    m = scalp()
    # Hairline, standing up and leaning back
    m += lock((0.0, 7.8, -3.0), (0.2, 12.4, -4.8), (0.5, 15.6, -1.0), 2.1, 1.5)
    m += pair(0, (2.3, 7.8, -3.0), (3.8, 11.6, -4.6), (5.2, 13.8, -1.0), 1.9, 1.3)
    # Crown
    m += lock((0.0, 7.4, -0.4), (0.2, 14.4, -0.2), (0.8, 18.6, 4.6), 3.2, 2.3)
    m += pair(0, (2.0, 7.4, -0.4), (4.6, 13.0, 0.0), (6.0, 16.4, 4.4), 2.7, 1.9)
    m += pair(0, (3.2, 6.8, 0.4), (7.4, 9.8, 1.0), (9.8, 11.8, 5.0), 2.3, 1.6)
    m += pair(0, (3.6, 5.4, 1.4), (7.8, 6.0, 3.0), (11.0, 5.4, 7.0), 2.0, 1.4)
    m += lock((0.0, 7.2, 2.4), (0.0, 13.0, 7.2), (-0.5, 13.6, 13.0), 3.2, 2.2)
    m += pair(0, (2.4, 6.4, 3.0), (5.2, 9.2, 8.0), (8.0, 8.0, 12.4), 2.7, 1.9)
    # Mane: short flicks outside, longer ones beneath, so its edge is ragged all the way down
    m += lock((0.0, 5.8, 3.6), (0.0, 3.6, 14.6), (0.0, -6.0, 14.2), 3.4, 2.3)
    m += pair(0, (2.2, 5.4, 3.6), (6.2, 2.8, 13.0), (6.6, -6.6, 13.0), 3.1, 2.1)
    m += pair(0, (3.2, 5.0, 3.2), (9.0, 2.4, 8.8), (10.6, -4.6, 10.6), 2.5, 1.7)
    m += pair(0, (3.2, 3.8, 3.4), (8.4, -2.0, 7.8), (9.4, -11.2, 9.6), 2.4, 1.6)
    m += lock((0.0, 4.6, 3.8), (0.0, -3.0, 13.0), (-0.8, -20.5, 10.0), 3.8, 2.3)
    m += pair(0, (1.8, 4.4, 3.8), (4.6, -4.0, 11.6), (4.2, -18.0, 10.4), 3.3, 2.1)
    m += pair(0, (2.8, 3.8, 3.6), (7.0, -4.0, 9.0), (7.4, -15.0, 9.6), 2.8, 1.8)
    m += pair(0, (1.2, 2.8, 4.0), (2.6, -6.0, 7.0), (2.2, -16.0, 6.0), 2.7, 1.4)
    return m


def bangs(style):
    """The locks that hang over the face in Super Saiyan 2."""
    global MADE
    MADE = made = []
    style(2)
    MADE = None
    return [t for root, tip, triangles in made if root[2] <= -3.0 and root[1] > 7 and tip[1] < 6.5 for t in triangles]


def super_saiyan_3(style):
    front = bangs(style)
    if style is spiky:
        # Without the long strand down the middle.
        front = lock((-1.6, 8.8, -3.7), (-4.0, 10.2, -6.3), (-3.9, 4.6, -5.0), 1.6, 0.7)
        front += lock((1.8, 8.8, -3.7), (4.2, 10.0, -6.1), (4.4, 4.8, -4.9), 1.5, 0.65)
        front += lock((0.6, 8.8, -3.9), (-0.6, 9.6, -5.9), (-1.5, 5.8, -5.1), 1.0, 0.45)
    return mane() + front


def spiky(s):
    return (base, super_saiyan, super_saiyan_2)[s]()


# In the order the character creator shows them. Bald has no mesh. The IDs are saved with characters: never rename one.
STYLES = {"spiky": spiky, "vegeta": vegeta, "raditz": raditz, "gohan": gohan, "vegito": vegito, "broly": broly,
          "caulifla": caulifla, "kale": kale, "trunks": trunks, "android_18": android, "videl": videl}
STATES = ("", "super_saiyan/", "super_saiyan_2/", "super_saiyan_3/")


def pixels(mesh):
    """Triangles in skin pixels again: x, height, depth."""
    return np.array(mesh) * (16, -16, 16)


def check(name, mesh):
    """Keeps both eyes visible and leaves room for a scouter lens 5.6 in front of the centre."""
    weights = np.array([(a / 6, b / 6, 1 - (a + b) / 6) for a in range(7) for b in range(7 - a)])
    points = np.einsum("pw,twc->tpc", weights, pixels(mesh)).reshape(-1, 3)
    x, h, d = np.abs(points[:, 0]), points[:, 1], points[:, 2]
    eyes = (x > 1.0) & (x < 3.4) & (h > 2) & (h < 4.1) & (d < -4)
    lens = (x < 4.0) & (h < 5.0) & (d < -5.45)
    body = (h < -1.0) & (d < 3.3) & (x < 4)
    for label, bad in (("over the eyes", eyes), ("in the lens", lens), ("inside the body", body)):
        if bad.any():
            print(f"  {name}: {bad.sum()} points {label}, e.g. {points[bad][0].round(1)}")


def shade(rgb, points, normal):
    """The same shading as HairShading.java, so the pictures match the game."""
    rgb = np.array(rgb, float)
    dark = rgb @ (0.3, 0.59, 0.11) / 255 < 0.4
    shadow = rgb * ((0.86, 0.74, 0.76) if dark else (0.86, 0.72, 0.45))
    light = rgb + (np.array((0x6F, 0x7F, 0xB5)) - rgb) * 0.45 if dark else rgb + (np.array((255, 0xF6, 0xB8)) - rgb) * 0.65
    reach = np.clip((np.linalg.norm(points - (0, -0.25, 0), axis=-1) - 0.3) / 0.6, 0, 1)[..., None]
    tone = np.where(reach < 0.45, shadow + (rgb - shadow) * (0.35 + reach / 0.45 * 0.65),
                    rgb + (light - rgb) * (reach - 0.45) / 0.55)
    lit = max(normal @ unit((-0.35, -0.65, -0.67)), normal @ unit((0.35, -0.65, 0.67)))
    return tone + (shadow - tone) * (0.85 if lit < 0.2 else 0.4 if lit < 0.55 else 0)


def draw(layers, yaw, size, scale, middle):
    """Orthographic picture. `layers` holds (mesh, rgb, shaded). `middle` is the skin-pixel height at the centre."""
    image = np.zeros((size, size, 4))
    depth = np.full((size, size), 1e9)
    c, s = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    for mesh, rgb, hair in layers:
        for tri in np.array(mesh, float):
            normal = np.cross(tri[1] - tri[0], tri[2] - tri[0])
            normal /= np.linalg.norm(normal) or 1
            x = tri[:, 0] * c - tri[:, 2] * s
            z = tri[:, 0] * s + tri[:, 2] * c
            px = size / 2 + x * 16 * scale
            py = size / 2 + (tri[:, 1] * 16 + middle) * scale
            area = (px[1] - px[0]) * (py[2] - py[0]) - (px[2] - px[0]) * (py[1] - py[0])
            if abs(area) < 1e-6:
                continue
            x0, x1 = max(0, int(px.min())), min(size, int(px.max()) + 2)
            y0, y1 = max(0, int(py.min())), min(size, int(py.max()) + 2)
            if x0 >= x1 or y0 >= y1:
                continue
            gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
            b = ((gx - px[0]) * (py[2] - py[0]) - (px[2] - px[0]) * (gy - py[0])) / area
            a = ((px[1] - px[0]) * (gy - py[0]) - (gx - px[0]) * (py[1] - py[0])) / area
            inside = (a >= 0) & (b >= 0) & (a + b <= 1)
            w = np.stack((1 - a - b, b, a), -1)
            deep = w @ z
            inside &= deep < depth[y0:y1, x0:x1]
            color = shade(rgb, w @ tri, normal) if hair else np.broadcast_to(
                np.array(rgb, float) * (0.82 + 0.18 * abs(normal @ (c * 0 - s, 0, -c))), w.shape)
            depth[y0:y1, x0:x1][inside] = deep[inside]
            image[y0:y1, x0:x1][inside] = np.concatenate((color, np.full(w.shape[:2] + (1,), 255.0)), -1)[inside]
    return Image.fromarray(np.clip(image, 0, 255).astype("uint8"))


def figure():
    skin = (222, 170, 130)
    parts = [(box(-4, 4, 0, 8, -4, 4), skin, False), (box(-4, 4, -12, 0, -2, 2), (90, 100, 130), False)]
    parts += [(box(*x, -12, 0, -2, 2), (76, 86, 116), False) for x in ((-8, -4), (4, 8))]
    parts.append((box(-4, 4, -24, -12, -2, 2), (62, 70, 96), False))
    parts += [(box(*x, 2.2, 4.2, -4.1, -3.9), (250, 250, 250), False) for x in ((-3.2, -1.4), (1.4, 3.2))]
    parts += [(box(*x, 2.2, 4.2, -4.15, -3.9), (20, 20, 26), False) for x in ((-2.0, -1.2), (1.2, 2.0))]
    return parts


def picture(mesh, name, folder=None):
    """A small picture for the creator: light grey, tinted there with the chosen colour."""
    large = draw([(mesh, (196, 196, 196), True)], -24, 192, 7.0, 8.0)
    head = draw([(box(-4, 4, 0, 8, -4, 4), (222, 170, 130), False)], -24, 192, 7.0, 8.0)
    # Only the part of the head in front of the hair stays, as a hole in the hair picture.
    both = draw([(mesh, (196, 196, 196), True), (box(-4, 4, 0, 8, -4, 4), (0, 0, 0), False)], -24, 192, 7.0, 8.0)
    hair = np.array(both)
    hair[(hair[..., :3].sum(-1) == 0)] = 0
    grey = hair[..., :3].mean(-1, keepdims=True).astype("uint8")
    hair = Image.fromarray(np.concatenate((np.repeat(grey, 3, -1), hair[..., 3:]), -1))
    own = folder is None
    folder = folder or PICTURES
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    hair.resize((48, 48), Image.BOX).save(path)
    if not own:
        return
    # Grey too: the creator tints it with the skin colour.
    head = np.array(head)
    head[..., :3] = np.clip(head[..., 0:1] * (235 / 222), 0, 255)
    Image.fromarray(head).resize((48, 48), Image.BOX).save(folder / "head.png")


PICTURES = OUT.parents[2] / "textures/gui/creator/hair"


def write(name, mesh, folder=None):
    data = struct.pack(">i", len(mesh))
    data += b"".join(struct.pack(">3f", *vertex) for triangle in mesh for vertex in triangle)
    path = (folder or OUT) / f"{name}.mesh"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)
    print(name, len(mesh), "triangles")


if __name__ == "__main__":
    rows = []
    for style, build in STYLES.items():
        for state, folder in enumerate(STATES):
            hair = super_saiyan_3(build) if state == 3 else build(state)
            # The first style's transformed hair is also the general one, for forms and styles without their own.
            write(folder.rstrip("/") if folder and style == "spiky" else folder + style, hair)
            check(folder + style, hair)
            rows.append((hair, ((110, 66, 40), (255, 201, 26), (255, 201, 26), (255, 201, 26))[state]))
        picture(rows[-4][0], style)
    if len(sys.argv) > 1:
        cell = 210
        sheet = Image.new("RGB", (cell * 11, cell * len(STYLES)), (150, 178, 214))
        for i, (hair, color) in enumerate(rows):
            for j, yaw in enumerate(((0, -35, -90, 180), (0, 180), (0, -35), (-35, -90, 180))[i % 4]):
                view = draw(figure() + [(hair, color, True)], yaw, cell, 6.4, 3.0)
                sheet.paste(view, (((0, 4, 6, 8)[i % 4] + j) * cell, i // 4 * cell), view)
        sheet.save(sys.argv[1])
