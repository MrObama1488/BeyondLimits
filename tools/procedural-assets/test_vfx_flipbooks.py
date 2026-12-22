#!/usr/bin/env python3
"""Unit tests for temporal flipbook metrics (Python standard library only)."""
import unittest
from analyze_vfx_flipbooks import frame_delta, analyze_sequence
from pathlib import Path
import tempfile
import struct
import zlib
from generate_vfx_masks import PNG_SIGNATURE, png_chunk


def png(path, size, gray):
    rows = bytearray()
    for _ in range(size):
        rows.append(0)
        for _ in range(size):
            rows.extend((gray, gray, gray, 255))
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    data = (PNG_SIGNATURE + png_chunk(b"IHDR", header)
            + png_chunk(b"IDAT", zlib.compress(bytes(rows)))
            + png_chunk(b"IEND", b""))
    path.write_bytes(data)


class FlipbookTemporalTests(unittest.TestCase):
    def test_identical_frame_delta_is_zero(self):
        self.assertEqual(frame_delta(bytes([12, 12, 12, 255] * 4),
                                     bytes([12, 12, 12, 255] * 4)), 0.0)

    def test_maximum_grayscale_delta_is_one(self):
        self.assertEqual(frame_delta(bytes([0, 0, 0, 255]),
                                     bytes([255, 255, 255, 255])), 1.0)

    def test_sequence_reports_loop_seam(self):
        with tempfile.TemporaryDirectory() as folder:
            paths = [Path(folder) / f"frame_{i:03d}.png" for i in range(4)]
            for path, value in zip(paths, (0, 32, 64, 32)):
                png(path, 4, value)
            report = analyze_sequence(paths)
            self.assertEqual(report["frame_count"], 4)
            self.assertGreater(report["loop_seam_delta"], 0.0)

    def test_static_sequence_is_rejected(self):
        with tempfile.TemporaryDirectory() as folder:
            paths = [Path(folder) / f"frame_{i:03d}.png" for i in range(4)]
            for path in paths:
                png(path, 4, 80)
            with self.assertRaisesRegex(ValueError, "identical"):
                analyze_sequence(paths)


if __name__ == "__main__":
    unittest.main()
