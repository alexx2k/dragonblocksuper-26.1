#!/usr/bin/env python3
"""Builds the three player hair meshes. Run from anywhere: python3 tools/hair/build_hair.py

Points are (x, height, depth) in skin pixels: x is screen-right when you face the player, height counts up from the
neck (the head is 0..8) and depth grows toward the back (the face is at -4). The skin's outer layer reaches 4.5
from the centre, so the scalp ends at 4.62 and starts inside the head. That leaves no gap with or without it.
"""
import math
import pathlib
import struct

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
    return solid(triangles)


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


def write(name, mesh):
    data = struct.pack(">i", len(mesh))
    data += b"".join(struct.pack(">3f", *vertex) for triangle in mesh for vertex in triangle)
    (OUT / f"{name}.mesh").write_bytes(data)
    print(name, len(mesh), "triangles")


if __name__ == "__main__":
    write("spiky", base())
    write("super_saiyan", super_saiyan())
    write("super_saiyan_2", super_saiyan_2())
