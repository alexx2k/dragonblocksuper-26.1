#!/usr/bin/env python3
"""Turns a Wavefront OBJ into a hair style for an addon: the mesh, and the picture for the character creator.

    python3 tools/hair/convert_hair.py afro.obj path/to/my_addon/src/main/resources/assets/myaddon afro
    python3 tools/hair/convert_hair.py afro_gold.obj .../assets/myaddon super_saiyan/afro

Model around a head that is a cube of 8 units with the middle of its bottom at the origin, up is +Y and the face looks
along +Z: Blender's usual OBJ export (Forward -Z, Up Y) of a head that faces -Y in Blender. Eyes are 2 to 4 units up.
Triangles must wind counter-clockwise seen from outside, which is what an outward normal in Blender means. Needs NumPy and
Pillow.
"""
import pathlib
import sys

import build_hair


def read(path):
    """Triangles in head coordinates: blocks, with height downwards and the face along -Z."""
    points, mesh = [], []
    for line in pathlib.Path(path).read_text().splitlines():
        words = line.split()
        if words[:1] == ["v"]:
            x, y, z = map(float, words[1:4])
            points.append((x / 16, -y / 16, -z / 16))
        elif words[:1] == ["f"]:
            corners = [int(word.split("/")[0]) for word in words[1:]]
            corners = [points[i - 1 if i > 0 else i] for i in corners]
            for i in range(1, len(corners) - 1):
                mesh.append((corners[0], corners[i], corners[i + 1]))
    return mesh


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    source, assets, name = sys.argv[1], pathlib.Path(sys.argv[2]), sys.argv[3]
    hair = read(source)
    if not 0 < len(hair) <= 65536:
        sys.exit(f"{source} has {len(hair)} triangles. It needs 1 to 65536")
    build_hair.write(name, hair, assets / "models/entity/player")
    build_hair.check(name, hair)
    if "/" not in name:
        build_hair.picture(hair, name, assets / "textures/gui/creator/hair")
