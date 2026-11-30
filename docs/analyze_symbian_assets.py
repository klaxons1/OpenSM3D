#!/usr/bin/env python3
"""Count packaged Z1 geometry. No device timing or visibility assumptions."""
import json
from pathlib import Path
import struct

ROOT = Path(__file__).resolve().parents[1]


class Reader:
    def __init__(self, path):
        self.path = path
        self.data = path.read_bytes()
        self.offset = 0

    def read(self, size):
        end = self.offset + size
        if size < 0 or end > len(self.data):
            raise ValueError(f"{self.path}: invalid read at {self.offset}")
        value = self.data[self.offset:end]
        self.offset = end
        return value

    def number(self, fmt):
        return struct.unpack(">" + fmt, self.read(struct.calcsize(">" + fmt)))[0]

    def done(self):
        if self.offset != len(self.data):
            raise ValueError(f"{self.path}: {len(self.data) - self.offset} unread bytes")


def mesh_counts(path):
    r = Reader(path)
    r.read(16)
    submeshes = r.number("B")
    materials = []
    for _ in range(submeshes):
        texture = r.read(r.number("B")).decode("ascii")
        materials.append((texture, r.number("b"), r.number("b"), r.number("b")))
    positions = [r.read(3) for _ in range(r.number("H"))]
    normals = [r.read(3) for _ in range(r.number("H"))]
    r.read(12)  # UV offsets and scale; constant within this vertex buffer.
    uvs = [r.read(2) for _ in range(r.number("H"))]
    triangles = r.number("H")
    faces = [(r.number("B"), r.number("B")) for _ in range(triangles)]
    if any(sub >= submeshes or length != 3 for sub, length in faces):
        raise ValueError(f"{path}: unsupported submesh or strip length")
    indices = [[r.number("H") for _ in range(3 * triangles)] for _ in range(3)]
    r.done()
    attributes = {
        (positions[p], normals[n], uvs[t])
        for p, n, t in zip(*indices)
    }
    # m3gCreateStripBuffer joins odd-length strips with three extra indices.
    # Every packaged strip has length three; every nonempty submesh starts odd.
    face_counts = [sum(sub == i for sub, _ in faces) for i in range(submeshes)]
    if any(count == 0 for count in face_counts):
        raise ValueError(f"{path}: empty submesh")
    return {
        "file": path.name,
        "triangles": triangles,
        "source_positions": len(positions),
        "expanded_vertices": 3 * triangles,
        "unique_attribute_vertices": len(attributes),
        "submeshes": submeshes,
        "joined_strip_indices": sum(6 * count - 3 for count in face_counts),
        "degenerate_strip_candidates": sum(5 * (count - 1) for count in face_counts),
        "alpha_test_100_submeshes": sum(alpha == 100 for _, alpha, _, _ in materials),
        "alpha_test_50_submeshes": sum(alpha == 50 for _, alpha, _, _ in materials),
        "alpha_test_submeshes": sum(alpha > 0 for _, alpha, _, _ in materials),
        "explicit_blend_submeshes": sum(blend != 0 for _, _, blend, _ in materials),
        # ResourceLoader uses the FIRST submesh's flag for the whole mesh.
        "culling_disabled": bool(materials and materials[0][3] == 1),
    }


def main():
    meshes = [mesh_counts(path) for path in sorted(
        (ROOT / "SM3D/res/gamedata/meshes").glob("*.z1"))]
    keys = ("triangles", "source_positions", "expanded_vertices",
            "unique_attribute_vertices", "submeshes", "joined_strip_indices",
            "degenerate_strip_candidates", "alpha_test_100_submeshes",
            "alpha_test_50_submeshes", "alpha_test_submeshes", "explicit_blend_submeshes")
    totals = {key: sum(mesh[key] for mesh in meshes) for key in keys}
    expanded = totals["expanded_vertices"]
    unique = totals["unique_attribute_vertices"]
    result = {
        "scope": "Each packaged Z1 file once; not a rendered frame. M3G files excluded.",
        "files": len(meshes),
        "totals": totals,
        "culling_disabled_files": sum(mesh["culling_disabled"] for mesh in meshes),
        "expanded_to_unique_ratio": expanded / unique,
        "attribute_storage_bytes": expanded * 16,
        "deduplicated_attribute_storage_bytes": unique * 16,
        "attribute_storage_reduction_percent": 100 * (expanded - unique) / expanded,
        "largest_by_triangles": sorted(meshes, key=lambda m: (-m["triangles"], m["file"]))[:10],
    }
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
