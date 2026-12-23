#!/usr/bin/env python3
"""Regression tests for the 2.5D layered cloud preview generator."""
from __future__ import annotations

import hashlib
import json
import math
import struct
import tempfile
import unittest
import zlib
from pathlib import Path

from generate_cloud_parallax import LAYERS, layer_pixel, render, write_sequence

PNG_SIGNATURE = b"\\x89PNG\\r\\n\\x1a\\n"


def decode_rgba8_png(path: Path) -> tuple[int, int, bytes]:
    data = path.read_bytes()
    if not data.startswith(PNG_SIGNATURE):
        raise AssertionError(f"{path.name}: invalid PNG signature")

    offset = len(PNG_SIGNATURE)
    width = height = 0
    idat = bytearray()
    saw_ihdr = saw_iend = False
    while offset < len(data):
        if offset + 12 > len(data):
            raise AssertionError(f"{path.name}: truncated PNG chunk")
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 12 + length
        if end > len(data):
            raise AssertionError(f"{path.name}: chunk exceeds file length")
        payload = data[offset + 8:offset + 8 + length]
        expected_crc = struct.unpack_from(">I", data, offset + 8 + length)[0]
        actual_crc = zlib.crc32(kind + payload) & 0xFFFFFFFF
        if actual_crc != expected_crc:
            raise AssertionError(f"{path.name}: {kind!r} CRC mismatch")

        if kind == b"IHDR":
            if saw_ihdr or offset != len(PNG_SIGNATURE) or length != 13:
                raise AssertionError(f"{path.name}: invalid IHDR placement")
            width, height, depth, color, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", payload
            )
            if (depth, color, compression, filtering, interlace) != (8, 6, 0, 0, 0):
                raise AssertionError(f"{path.name}: expected non-interlaced RGBA8")
            saw_ihdr = True
        elif kind == b"IDAT":
            if not saw_ihdr or saw_iend:
                raise AssertionError(f"{path.name}: invalid IDAT placement")
            idat.extend(payload)
        elif kind == b"IEND":
            if length != 0:
                raise AssertionError(f"{path.name}: non-empty IEND")
            saw_iend = True
            offset = end
            break
        else:
            raise AssertionError(f"{path.name}: unexpected PNG chunk {kind!r}")
        offset = end

    if not (saw_ihdr and saw_iend) or offset != len(data):
        raise AssertionError(f"{path.name}: incomplete PNG or trailing bytes")
    raw = zlib.decompress(bytes(idat))
    stride = width * 4
    if len(raw) != height * (stride + 1):
        raise AssertionError(f"{path.name}: decoded byte count mismatch")
    for y in range(height):
        if raw[y * (stride + 1)] != 0:
            raise AssertionError(f"{path.name}: unsupported row filter")
    return width, height, raw


class CloudParallaxTests(unittest.TestCase):
    def test_fixed_seed_is_deterministic(self):
        self.assertEqual(render(32, 1488, 0.7, LAYERS[1]), render(32, 1488, 0.7, LAYERS[1]))

    def test_each_layer_cycle_closes_at_full_phase(self):
        for layer in LAYERS:
            with self.subTest(layer=layer["name"]):
                self.assertEqual(
                    render(32, 1488, 0.0, layer),
                    render(32, 1488, 2.0 * math.pi, layer),
                )

    def test_depth_layers_are_distinct(self):
        images = [render(32, 1488, 0.9, layer) for layer in LAYERS]
        self.assertEqual(len(set(images)), len(LAYERS))

    def test_declared_layer_radii_change_the_silhouette(self):
        layer = dict(LAYERS[1])
        original = render(32, 1488, 0.9, layer)
        layer["radius_x"] *= 0.72
        self.assertNotEqual(original, render(32, 1488, 0.9, layer))

    def test_rgb_is_grayscale_and_coverage_has_soft_edges(self):
        for layer in LAYERS:
            raw = render(32, 1488, 1.1, layer)
            alphas = []
            densities = []
            row_stride = 32 * 4 + 1
            for y in range(32):
                row_start = y * row_stride + 1
                row = raw[row_start:row_start + 32 * 4]
                for index in range(0, len(row), 4):
                    red, green, blue, alpha = row[index:index + 4]
                    self.assertEqual((red, green, blue), (red, red, red))
                    alphas.append(alpha)
                    densities.append(red)
            self.assertEqual(min(alphas), 0)
            self.assertEqual(max(alphas), 255)
            self.assertTrue(any(0 < value < 255 for value in alphas))
            self.assertTrue(any(value > 0 for value in densities))

    def test_phase_changes_each_layer(self):
        for layer in LAYERS:
            with self.subTest(layer=layer["name"]):
                self.assertNotEqual(render(32, 1488, 0.0, layer), render(32, 1488, 1.0, layer))

    def test_manifest_depth_order_and_hashes_match_decoded_files(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            manifest = write_sequence(root, 64, 4, 12, 1488)
            disk_manifest = json.loads((root / "manifest.json").read_text(encoding="utf-8"))
            self.assertEqual(disk_manifest, manifest)
            self.assertEqual(
                [layer["name"] for layer in manifest["layers"]],
                ["background", "midground", "foreground"],
            )
            depths = [layer["depth"] for layer in manifest["layers"]]
            self.assertEqual(depths, sorted(depths, reverse=True))
            self.assertEqual(manifest["status"], "PREVIEW_ONLY_NOT_RUNTIME")
            self.assertEqual(manifest["size"], [64, 64])

            for layer in manifest["layers"]:
                self.assertEqual(len(layer["frames"]), 4)
                self.assertEqual(len(layer["sha256"]), 4)
                for filename, expected_hash in zip(layer["frames"], layer["sha256"]):
                    image_path = root / layer["name"] / filename
                    self.assertTrue(image_path.is_file())
                    self.assertEqual(hashlib.sha256(image_path.read_bytes()).hexdigest(), expected_hash)
                    width, height, raw = decode_rgba8_png(image_path)
                    self.assertEqual((width, height), (64, 64))
                    self.assertEqual(len(raw), height * (width * 4 + 1))


if __name__ == "__main__":
    unittest.main()
