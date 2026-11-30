#!/usr/bin/env python3
"""Check packaging, CLDC StackMap presence, class versions, and JAD consistency."""
from pathlib import Path
import struct
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]


class Reader:
    def __init__(self, data):
        self.data = data
        self.offset = 0

    def take(self, size):
        result = self.data[self.offset:self.offset + size]
        if len(result) != size:
            raise ValueError("Truncated class file")
        self.offset += size
        return result

    def u1(self):
        return self.take(1)[0]

    def u2(self):
        return struct.unpack(">H", self.take(2))[0]

    def u4(self):
        return struct.unpack(">I", self.take(4))[0]


def attributes(reader, pool):
    for _ in range(reader.u2()):
        name = pool[reader.u2()]
        yield name, reader.take(reader.u4())


def has_branch(code):
    # Decode instruction boundaries; operand bytes can look like branch opcodes.
    lengths = {16: 2, 17: 3, 18: 2, 19: 3, 20: 3, 132: 3, 169: 2,
               185: 5, 186: 5, 187: 3, 188: 2, 189: 3, 192: 3, 193: 3, 197: 4}
    for opcode in list(range(21, 26)) + list(range(54, 59)):
        lengths[opcode] = 2
    for opcode in range(178, 185):
        lengths[opcode] = 3
    offset = 0
    while offset < len(code):
        opcode = code[offset]
        if 153 <= opcode <= 168 or opcode in (170, 171, 198, 199, 200, 201):
            return True
        if opcode == 196:  # wide
            offset += 6 if code[offset + 1] == 132 else 4
        else:
            offset += lengths.get(opcode, 1)
    return False


def check_class(data):
    reader = Reader(data)
    assert reader.u4() == 0xCAFEBABE, "class magic"
    minor, major = reader.u2(), reader.u2()
    assert (major, minor) == (47, 0), (major, minor)
    count = reader.u2()
    pool = [None] * count
    index = 1
    while index < count:
        tag = reader.u1()
        if tag == 1:
            # Names used here are ASCII; arbitrary Java strings use modified UTF-8.
            pool[index] = reader.take(reader.u2()).decode("utf-8", errors="replace")
        elif tag in (3, 4, 9, 10, 11, 12):
            reader.take(4)
        elif tag in (7, 8):
            reader.take(2)
        elif tag in (5, 6):
            reader.take(8)
            index += 1
        else:
            raise AssertionError("Unsupported CLDC constant pool tag: " + str(tag))
        index += 1
    reader.take(6)  # access, this class, superclass
    reader.take(2 * reader.u2())
    for _ in range(reader.u2()):
        reader.take(6)
        list(attributes(reader, pool))
    mapped_methods = 0
    methods = 0
    for _ in range(reader.u2()):
        reader.take(6)
        for name, value in attributes(reader, pool):
            if name != "Code":
                continue
            methods += 1
            body = Reader(value)
            body.take(4)
            code = body.take(body.u4())
            handlers = body.u2()
            body.take(handlers * 8)
            nested = dict(attributes(body, pool))
            assert "StackMapTable" not in nested, "Java SE frames, not CLDC frames"
            if has_branch(code) or handlers:
                assert "StackMap" in nested, "Missing CLDC frames in control-flow method"
            if "StackMap" in nested:
                mapped_methods += 1
            assert body.offset == len(value), "Code attribute length"
    list(attributes(reader, pool))
    assert reader.offset == len(data), "Class file length"
    return methods, mapped_methods


def properties(data):
    return dict(line.split(": ", 1) for line in data.decode("utf-8").splitlines() if ": " in line)


def main():
    jar = Path(sys.argv[1]).resolve()
    classes = methods = mapped_methods = 0
    with zipfile.ZipFile(jar) as archive:
        names = archive.namelist()
        assert len(names) == len(set(names)), "Duplicate ZIP entries"
        assert archive.testzip() is None, "ZIP CRC failure"
        manifest = properties(archive.read("META-INF/MANIFEST.MF"))
        assert manifest["MicroEdition-Configuration"] == "CLDC-1.1"
        assert manifest["MicroEdition-Profile"] == "MIDP-2.0"
        assert manifest["MIDlet-1"].endswith(",code.Main")
        assert "code/Main.class" in names
        for name in names:
            if name.endswith(".class"):
                assert name.startswith("code/"), "API stubs or tests bundled: " + name
                count, mapped = check_class(archive.read(name))
                methods += count
                mapped_methods += mapped
                classes += 1
        resources = [path for path in (ROOT / "SM3D/res").rglob("*") if path.is_file()]
        for path in resources:
            assert archive.read(path.relative_to(ROOT / "SM3D/res").as_posix()) == path.read_bytes(), path
    jad = properties(jar.with_suffix(".jad").read_bytes())
    assert jad["MIDlet-Jar-URL"] == jar.name
    assert int(jad["MIDlet-Jar-Size"]) == jar.stat().st_size
    for key, value in manifest.items():
        assert jad[key] == value, key
    assert mapped_methods > 0, "No CLDC preverification frames found"
    print(f"PASS: {classes} class files (47.0), {methods} code methods, "
          f"{mapped_methods} CLDC StackMap methods, {len(resources)} unchanged resources; JAD size matches.")


if __name__ == "__main__":
    main()
