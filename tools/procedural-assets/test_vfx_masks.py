#!/usr/bin/env python3
"""Dependency-free regression tests for generate_vfx_masks.py.

Run from the repository root:
    python -m unittest tools/procedural-assets/test_vfx_masks.py

The tests use temporary directories and never write preview files into runtime assets.
"""
from __future__ import annotations

import importlib.util
import struct
import tempfile
import unittest
import zlib
from pathlib import Path

GENERATOR = Path(__file__).with_name("generate_vfx_masks.py")
SPEC = importlib.util.spec_from_file_location("generate_vfx_masks", GENERATOR)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Cannot load generator: {GENERATOR}")
MASKS = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MASKS)


def decode_png(path: Path) -> tuple[int, int, bytes]:
    """Decode the generator's RGBA8 PNG stream and validate chunk CRCs."""
    data = path.read_bytes()
    if not data.startswith(MASKS.PNG_SIGNATURE):
        raise AssertionError("invalid PNG signature")
    offset = len(MASKS.PNG_SIGNATURE)
    width = height = None
    compressed = bytearray()
    saw_end = False
    while offset < len(data):
        length = struct.unpack_from(">I", data, offset)[0]
        offset += 4
        kind = data[offset:offset + 4]
        offset += 4
        payload = data[offset:offset + length]
        offset += length
        expected_crc = struct.unpack_from(">I", data, offset)[0]
        offset += 4
        if zlib.crc32(kind + payload) & 0xFFFFFFFF != expected_crc:
            raise AssertionError(f"bad {kind!r} CRC")
        if kind == b"IHDR":
            width, height, depth, color, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", payload
            )
            if (depth, color, compression, filtering, interlace) != (8, 6, 0, 0, 0):
                raise AssertionError("unexpected PNG encoding")
        elif kind == b"IDAT":
            compressed.extend(payload)
        elif kind == b"IEND":
            saw_end = True
            break
    if not saw_end or width is None or height is None:
        raise AssertionError("incomplete PNG")
    raw = zlib.decompress(bytes(compressed))
    stride = width * 4
    if len(raw) != height * (stride + 1):
        raise AssertionError("unexpected decompressed image size")
    # The generator emits filter type 0 for every scanline.
    pixels = bytearray()
    for row in range(height):
        start = row * (stride + 1)
        if raw[start] != 0:
            raise AssertionError("unsupported scanline filter")
        pixels.extend(raw[start + 1:start + 1 + stride])
    return width, height, bytes(pixels)


class VfxMaskGeneratorTests(unittest.TestCase):
    def test_all_maps_are_valid_rgba8_pngs(self) -> None:
        kinds = ("cloud_density", "smoke_erosion", "energy_rim", "soft_disc", "ember_mask")
        with tempfile.TemporaryDirectory() as directory:
            for kind in kinds:
                with self.subTest(kind=kind):
                    path = Path(directory) / f"{kind}.png"
                    MASKS.write_png(path, 64, kind, 1488)
                    width, height, pixels = decode_png(path)
                    self.assertEqual((width, height), (64, 64))
                    self.assertEqual(len(pixels), 64 * 64 * 4)
                    for index in range(0, len(pixels), 4):
                        red, green, blue, alpha = pixels[index:index + 4]
                        self.assertEqual((red, green, blue), (red, red, red))
                        if kind in ("cloud_density", "smoke_erosion", "energy_rim"):
                            self.assertEqual(alpha, 255)

    def test_generation_is_byte_deterministic_for_same_seed(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            first = Path(directory) / "first.png"
            second = Path(directory) / "second.png"
            MASKS.write_png(first, 64, "cloud_density", 1488)
            MASKS.write_png(second, 64, "cloud_density", 1488)
            self.assertEqual(first.read_bytes(), second.read_bytes())

    def test_seed_changes_procedural_content(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            first = Path(directory) / "seed-a.png"
            second = Path(directory) / "seed-b.png"
            MASKS.write_png(first, 64, "smoke_erosion", 1488)
            MASKS.write_png(second, 64, "smoke_erosion", 1489)
            self.assertNotEqual(first.read_bytes(), second.read_bytes())

    def test_soft_maps_have_transparent_and_opaque_samples(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            for kind in ("soft_disc", "ember_mask"):
                with self.subTest(kind=kind):
                    path = Path(directory) / f"{kind}.png"
                    MASKS.write_png(path, 64, kind, 1488)
                    _, _, pixels = decode_png(path)
                    alpha = pixels[3::4]
                    self.assertLess(min(alpha), 255)
                    self.assertGreater(max(alpha), 0)


if __name__ == "__main__":
    unittest.main()
