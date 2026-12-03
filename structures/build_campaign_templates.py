"""Build the four campaign-only Recurrent Complex Volts 1.12.2 archives."""

import gzip
import json
import struct
import zipfile
from pathlib import Path


def field_station(x, y, z):
    if y == 0:
        return "stonebrick"
    if y == 3:
        return "glowstone" if (x, z) == (3, 3) else "stonebrick"
    if z in (0, 6):
        return "air" if x == 3 else "stonebrick"
    if x in (0, 6):
        return "glass" if y == 2 else "stonebrick"
    return "bookshelf" if (x, y, z) == (1, 1, 3) else "air"


def old_factory(x, y, z):
    if y == 0:
        return "stonebrick"
    if y == 5:
        return "glass" if z == 4 else "brick_block"
    if z in (0, 8):
        return "air" if 5 <= x <= 7 and y < 4 else "brick_block"
    if x in (0, 12):
        return "glass" if y == 3 and z % 2 == 0 else "brick_block"
    if y == 4 and z % 3 == 1:
        return "glowstone" if x == 6 else "iron_block"
    if y == 1 and z == 4 and x in (3, 4, 9):
        return "iron_block"
    return "crafting_table" if (x, y, z) == (9, 1, 2) else "air"


def relay(x, y, z):
    if y == 0:
        return "stonebrick"
    if (x, y, z) == (1, 1, 4):
        return "iron_block"
    if x in (0, 6) and z in (0, 6):
        return "glowstone" if y == 3 else "stonebrick"
    if y == 3:
        return "stonebrick"
    return "air"


def farmstead(x, y, z):
    if y == 0:
        return "planks" if x <= 4 or x >= 8 else "grass"
    if (x, y, z) == (10, 1, 3):
        return "bookshelf"
    if (x <= 4 or x >= 8) and y == 3:
        return "planks"
    if x in (0, 12) or (z in (0, 5) and (x <= 4 or x >= 8)):
        return "glass" if y == 2 and x % 2 == 1 else "planks"
    return "air"


def nbt_string(value):
    data = value.encode("ascii")
    return struct.pack(">H", len(data)) + data


def tag(kind, name, payload):
    return bytes([kind]) + nbt_string(name) + payload


def integer(value):
    return struct.pack(">i", value)


def byte_array(name, value):
    return tag(7, name, integer(len(value)) + value)


def compound(name, *children):
    return tag(10, name, b"".join(children) + b"\0")


def world_data(size, block_at):
    width, height, depth = size
    # IvBlockCollection makes X the fastest axis, then Y, then Z.
    blocks = ["minecraft:" + block_at(x, y, z)
              for z in range(depth) for y in range(height) for x in range(width)]
    palette = {name: index for index, name in enumerate(dict.fromkeys(blocks))}
    bits = (len(palette) - 1).bit_length()
    packed = bytearray((len(blocks) * bits + 7) // 8)
    for index, block in enumerate(blocks):
        for bit in range(bits):
            offset = index * bits + bit
            if palette[block] & (1 << (bits - bit - 1)):
                packed[offset // 8] |= 1 << (7 - offset % 8)
    collection = compound("blockCollection",
                          tag(3, "width", integer(width)), tag(3, "height", integer(height)),
                          tag(3, "length", integer(depth)), compound("blocks", compound("blocksCompressed",
                              byte_array("data_bytes", packed), tag(1, "data_bitLength", bytes([bits])),
                              tag(3, "data_length", integer(len(blocks))))),
                          byte_array("metadata", bytes(len(blocks))), tag(9, "mapping", b"\x08"
                              + integer(len(palette)) + b"".join(map(nbt_string, palette))))
    return compound("", collection, tag(9, "tileEntities", b"\x0a" + integer(0)),
                    tag(9, "entities", b"\x0a" + integer(0)))


def build(directory):
    templates = {"field_station": ((7, 4, 7), field_station), "old_factory": ((13, 6, 9), old_factory),
                 "rduc_relay": ((7, 4, 7), relay), "farmstead": ((13, 4, 6), farmstead)}
    directory.mkdir(parents=True, exist_ok=True)
    for template, (size, block_at) in templates.items():
        name = "rdp_campaign_" + template
        metadata = {
            "version": 3, "generationInfos": [], "rotatable": False, "mirrorable": False, "blocking": True,
            "transformer": {"type": "multi", "transformer": {"id": name, "dataPreset": "structure",
                            "data": {"environmentMatcher": "", "transformers": []}}},
            "metadata": {"authors": "RDP", "comment": "Placed by the Military Core campaign"},
            "customData": {}, "variableDomain": {"variables": []}, "dependencyExpression": ""
        }
        with zipfile.ZipFile(directory / (name + ".rcst"), "w") as archive:
            archive.writestr(zipfile.ZipInfo("structure.json"), json.dumps(metadata, separators=(",", ":")))
            archive.writestr(zipfile.ZipInfo("worldData.nbt"), gzip.compress(world_data(size, block_at), mtime=0))


if __name__ == "__main__":
    build(Path(__file__).resolve().parent / "active")
