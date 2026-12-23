"""Testovacia plocha pre GameTesty Civilization: 9×4×9 (kamenná podlaha, nad ňou vzduch), DataVersion 4790 (MC 26.1.2).

Použitie: python3 -I tools/art/civ_test_structure.py <výstup.nbt> [šírka výška hĺbka vrstvy_kameňa]
Veľká plocha na všetky plány (plot_big): 49 10 49 9
"""
import gzip
import struct
import sys

TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def name(n):
    b = n.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def t_int(n, v):
    return bytes([TAG_INT]) + name(n) + struct.pack(">i", v)


def t_str(n, v):
    return bytes([TAG_STRING]) + name(n) + name(v)


def t_list(n, typ, items):
    return bytes([TAG_LIST]) + name(n) + bytes([typ]) + struct.pack(">i", len(items)) + b"".join(items)


def compound_payload(*tags):
    return b"".join(tags) + bytes([TAG_END])


def int_payload(v):
    return struct.pack(">i", v)


def main(out, sx=9, sy=4, sz=9, ground=1):
    blocks = []
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                pos = t_list("pos", TAG_INT, [int_payload(x), int_payload(y), int_payload(z)])
                blocks.append(compound_payload(pos, t_int("state", 0 if y < ground else 1)))
    palette = [compound_payload(t_str("Name", "minecraft:stone")), compound_payload(t_str("Name", "minecraft:air"))]
    root = bytes([TAG_COMPOUND]) + name("") + compound_payload(
        t_int("DataVersion", 4790),
        t_list("size", TAG_INT, [int_payload(sx), int_payload(sy), int_payload(sz)]),
        t_list("palette", TAG_COMPOUND, palette),
        t_list("blocks", TAG_COMPOUND, blocks),
        t_list("entities", TAG_END, []),
    )
    with gzip.open(out, "wb") as f:
        f.write(root)


if __name__ == "__main__":
    main(sys.argv[1], *map(int, sys.argv[2:]))
