#!/usr/bin/env python3
"""Analyze procedural VFX mask previews without third-party dependencies.

Numeric regression checks only; this is not a perceptual or in-game quality test.
"""
from __future__ import annotations
import argparse
import json
import math
import struct
import zlib
from pathlib import Path

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
EXPECTED = ("cloud_density", "smoke_erosion", "energy_rim", "soft_disc", "ember_mask")


def read_rgba_png(path: Path) -> tuple[int, int, bytes]:
    data = path.read_bytes()
    if not data.startswith(PNG_SIGNATURE):
        raise ValueError(f"{path}: invalid PNG signature")
    offset = len(PNG_SIGNATURE)
    width = height = None
    compressed = bytearray()
    ended = False
    while offset < len(data):
        if offset + 8 > len(data):
            raise ValueError(f"{path}: truncated chunk header")
        length = struct.unpack_from(">I", data, offset)[0]
        offset += 4
        kind = data[offset:offset + 4]
        offset += 4
        if offset + length + 4 > len(data):
            raise ValueError(f"{path}: truncated {kind!r} chunk")
        payload = data[offset:offset + length]
        offset += length
        crc = struct.unpack_from(">I", data, offset)[0]
        offset += 4
        if zlib.crc32(kind + payload) & 0xFFFFFFFF != crc:
            raise ValueError(f"{path}: invalid {kind.decode('ascii', 'replace')} CRC")
        if kind == b"IHDR":
            if len(payload) != 13:
                raise ValueError(f"{path}: malformed IHDR")
            width, height, depth, color, compression, filtering, interlace = struct.unpack(">IIBBBBB", payload)
            if (depth, color, compression, filtering, interlace) != (8, 6, 0, 0, 0):
                raise ValueError(f"{path}: expected non-interlaced RGBA8 PNG")
        elif kind == b"IDAT":
            compressed.extend(payload)
        elif kind == b"IEND":
            ended = True
            break
    if not ended or width is None or height is None:
        raise ValueError(f"{path}: incomplete PNG")
    raw = zlib.decompress(bytes(compressed))
    stride = width * 4
    if len(raw) != height * (stride + 1):
        raise ValueError(f"{path}: decompressed size mismatch")
    pixels = bytearray()
    for y in range(height):
        start = y * (stride + 1)
        if raw[start] != 0:
            raise ValueError(f"{path}: unsupported PNG filter {raw[start]}")
        pixels.extend(raw[start + 1:start + 1 + stride])
    return width, height, bytes(pixels)


def summarize(path: Path) -> dict[str, object]:
    width, height, pixels = read_rgba_png(path)
    gray = [pixels[i] for i in range(0, len(pixels), 4)]
    alpha = [pixels[i] for i in range(3, len(pixels), 4)]
    for i in range(0, len(pixels), 4):
        if pixels[i] != pixels[i + 1] or pixels[i] != pixels[i + 2]:
            raise ValueError(f"{path}: RGB channels are not neutral grayscale")
    mean = sum(gray) / len(gray)
    variance = sum((value - mean) ** 2 for value in gray) / len(gray)
    histogram = [0] * 16
    for value in gray:
        histogram[min(15, value // 16)] += 1
    edge_total = edge_count = 0
    for y in range(height):
        for x in range(width):
            i = y * width + x
            if x + 1 < width:
                edge_total += abs(gray[i] - gray[i + 1]); edge_count += 1
            if y + 1 < height:
                edge_total += abs(gray[i] - gray[i + width]); edge_count += 1
    return {
        "file": path.name, "size": [width, height],
        "mean_luma": round(mean, 2),
        "stddev_luma": round(math.sqrt(variance), 2),
        "occupied_histogram_bins": sum(count > 0 for count in histogram),
        "alpha_coverage": round(sum(v > 0 for v in alpha) / len(alpha), 4),
        "opaque_fraction": round(sum(v == 255 for v in alpha) / len(alpha), 4),
        "mean_neighbor_delta": round(edge_total / max(1, edge_count), 2),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path,
                        default=Path(__file__).resolve().parent / "preview-output")
    args = parser.parse_args()
    reports, failures = [], []
    for kind in EXPECTED:
        paths = sorted(args.directory.glob(f"{kind}_*.png"))
        if not paths:
            failures.append(f"missing {kind} map")
        for path in paths:
            try:
                report = summarize(path); reports.append(report)
                if report["stddev_luma"] < 3.0:
                    failures.append(f"{path.name}: near-uniform grayscale field")
                if report["occupied_histogram_bins"] < 4:
                    failures.append(f"{path.name}: fewer than four occupied tonal bins")
                if kind in ("cloud_density", "smoke_erosion", "energy_rim") and report["opaque_fraction"] != 1.0:
                    failures.append(f"{path.name}: expected fully opaque alpha")
                if kind in ("soft_disc", "ember_mask") and report["alpha_coverage"] >= 1.0:
                    failures.append(f"{path.name}: expected some transparent pixels")
            except (OSError, ValueError, zlib.error) as error:
                failures.append(str(error))
    print(json.dumps({"status": "PASS" if not failures else "FAIL",
                      "reports": reports, "failures": failures}, indent=2))
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
