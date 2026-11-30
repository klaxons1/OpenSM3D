#!/usr/bin/env python3
"""Check packaged M3G alpha invariants before converting shared textures to RGB.

This is a narrow format inspection, not a complete M3G validator or renderer.
"""
from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
NODE_TYPES = {5, 9, 12, 14, 15, 16, 18, 22}


class Reader:
    def __init__(self, data):
        self.data = data
        self.offset = 0

    def take(self, size):
        value = self.data[self.offset:self.offset + size]
        assert len(value) == size, "Truncated M3G data"
        self.offset += size
        return value

    def byte(self):
        return self.take(1)[0]

    def integer(self):
        return struct.unpack("<I", self.take(4))[0]


def objects(path):
    data = Reader(path.read_bytes())
    assert data.take(12) == b"\xabJSR184\xbb\r\n\x1a\n", path
    while data.offset < len(data.data):
        compression = data.byte()
        total = data.integer()
        uncompressed = data.integer()
        assert total >= 13 and compression in (0, 1), path
        payload = data.take(total - 13)
        data.take(4)  # Section checksum; this tool does not validate checksums.
        if compression:
            payload = zlib.decompress(payload)
        assert len(payload) == uncompressed, path
        section = Reader(payload)
        while section.offset < len(payload):
            kind = section.byte()
            yield kind, Reader(section.take(section.integer()))


def skip_object(reader):
    reader.integer()  # User ID.
    reader.take(reader.integer() * 4)  # Animation-track references.
    for _ in range(reader.integer()):
        reader.integer()  # User parameter ID.
        reader.take(reader.integer())


def main():
    files = sorted((ROOT / "SM3D/res/gamedata/meshes/m3g").glob("*.m3g"))
    assert files, "No M3G assets found"
    nodes = buffers = materials = tracks = 0
    for path in files:
        for kind, obj in objects(path):
            if kind in (0, 255):  # File header and external references.
                continue
            skip_object(obj)
            if kind in NODE_TYPES:
                if obj.byte():  # Component transform.
                    obj.take(40)
                if obj.byte():  # General transform.
                    obj.take(64)
                obj.take(2)  # Rendering and picking flags.
                assert obj.byte() == 255, f"{path}: nonopaque node alpha; review RGB conversion"
                nodes += 1
            elif kind == 21:  # VertexBuffer.
                assert obj.take(4)[3] == 255, f"{path}: nonopaque default vertex alpha"
                obj.take(24)  # Positions, position bias/scale, normals.
                assert obj.integer() == 0, f"{path}: vertex colors require an alpha review"
                buffers += 1
            elif kind == 13:  # Material.
                obj.take(3)  # Ambient RGB.
                assert obj.take(4)[3] == 255, f"{path}: nonopaque diffuse alpha"
                materials += 1
            elif kind == 2:  # AnimationTrack.
                obj.take(8)  # Sequence and controller.
                assert obj.integer() != 256, f"{path}: ALPHA animation requires an RGB conversion review"
                tracks += 1
    print(f"PASS: {len(files)} M3G files; {nodes} opaque nodes, {buffers} opaque vertex buffers, "
          f"{materials} opaque materials, {tracks} non-alpha animation tracks.")


if __name__ == "__main__":
    main()
