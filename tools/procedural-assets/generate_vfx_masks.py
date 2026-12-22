#!/usr/bin/env python3
"""Deterministic, dependency-free VFX mask generator.

Outputs are art-direction previews only. They are intentionally outside
src/main/resources until Central Development approves a texture sampling contract.
"""
from __future__ import annotations

import argparse
import json
import math
import struct
import zlib
from pathlib import Path

DEFAULT_SIZE = 256
DEFAULT_SEED = 1488
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def hash2(ix: int, iy: int, seed: int) -> float:
    n = (ix * 374761393 + iy * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n ^= n >> 16
    return n / 4294967295.0


def smooth(t: float) -> float:
    return t * t * (3.0 - 2.0 * t)


def value_noise(x: float, y: float, period: int, seed: int) -> float:
    x0, y0 = math.floor(x), math.floor(y)
    fx, fy = smooth(x - x0), smooth(y - y0)
    x1, y1 = x0 + 1, y0 + 1
    a = hash2(x0 % period, y0 % period, seed)
    b = hash2(x1 % period, y0 % period, seed)
    c = hash2(x0 % period, y1 % period, seed)
    d = hash2(x1 % period, y1 % period, seed)
    top = a + (b - a) * fx
    bottom = c + (d - c) * fx
    return top + (bottom - top) * fy


def fbm(u: float, v: float, size: int, seed: int, octaves: int = 5) -> float:
    total = weight = 0.0
    amplitude = 0.55
    for octave in range(octaves):
        period = 4 << octave
        total += value_noise(u * period, v * period, period, seed + octave * 7919) * amplitude
        weight += amplitude
        amplitude *= 0.5
    return total / weight


def clamp01(value: float) -> float:
    return max(0.0, min(1.0, value))


def smoothstep(edge0: float, edge1: float, value: float) -> float:
    t = clamp01((value - edge0) / (edge1 - edge0))
    return t * t * (3.0 - 2.0 * t)


def field_value(kind: str, u: float, v: float, size: int, seed: int) -> tuple[int, int]:
    dx, dy = u - 0.5, v - 0.5
    radius = math.sqrt(dx * dx + dy * dy) * 2.0
    n0 = fbm(u, v, size, seed)
    n1 = fbm((u + 0.173) % 1.0, (v + 0.619) % 1.0, size, seed + 31337, 4)

    if kind == "cloud_density":
        value = smoothstep(0.30, 0.72, 0.58 * n0 + 0.42 * n1)
        alpha = 255
    elif kind == "smoke_erosion":
        base = 0.66 * n0 + 0.34 * n1
        ridges = 1.0 - abs(2.0 * n1 - 1.0)
        value = smoothstep(0.22, 0.78, 0.72 * base + 0.28 * ridges)
        alpha = 255
    elif kind == "energy_rim":
        warped = radius + (n0 - 0.5) * 0.20 + (n1 - 0.5) * 0.07
        ring = 1.0 - abs(warped - 0.70) / 0.20
        value = smoothstep(0.08, 0.82, ring)
        alpha = 255
    elif kind == "soft_disc":
        falloff = 1.0 - smoothstep(0.12, 1.0, radius)
        value = falloff
        alpha = round(255 * falloff)
    elif kind == "ember_mask":
        warped = radius + (n0 - 0.5) * 0.12
        core = 1.0 - smoothstep(0.12, 0.88, warped)
        breakup = smoothstep(0.28, 0.82, 0.62 * n0 + 0.38 * n1)
        value = core * (0.32 + 0.68 * breakup)
        alpha = round(255 * value)
    else:
        raise ValueError(f"unknown map type: {kind}")

    gray = round(255 * clamp01(value))
    return gray, alpha


def png_chunk(kind: bytes, payload: bytes) -> bytes:
    body = kind + payload
    return struct.pack(">I", len(payload)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)


def write_png(path: Path, size: int, kind: str, seed: int) -> None:
    rows = bytearray()
    for y in range(size):
        rows.append(0)
        v = y / size
        for x in range(size):
            u = x / size
            gray, alpha = field_value(kind, u, v, size, seed)
            rows.extend((gray, gray, gray, alpha))
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    encoded = (PNG_SIGNATURE
               + png_chunk(b"IHDR", header)
               + png_chunk(b"IDAT", zlib.compress(bytes(rows), 9))
               + png_chunk(b"IEND", b""))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(encoded)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--size", type=int, default=DEFAULT_SIZE)
    parser.add_argument("--seed", type=int, default=DEFAULT_SEED)
    parser.add_argument("--output", type=Path,
                        default=Path(__file__).resolve().parent / "preview-output")
    args = parser.parse_args()
    if args.size < 64 or args.size > 1024 or args.size & (args.size - 1):
        parser.error("--size must be a power of two from 64 through 1024")

    kinds = ("cloud_density", "smoke_erosion", "energy_rim", "soft_disc", "ember_mask")
    manifest = {
        "status": "PREVIEW_ONLY_NOT_RUNTIME",
        "generator": "generate_vfx_masks.py",
        "size": [args.size, args.size],
        "format": "PNG RGBA8",
        "seed": args.seed,
        "color_channels": "neutral grayscale replicated into RGB",
        "alpha": {
            "cloud_density": "opaque; density is grayscale",
            "smoke_erosion": "opaque; erosion field is grayscale",
            "energy_rim": "opaque; rim intensity is grayscale",
            "soft_disc": "radial falloff; grayscale and alpha carry intensity",
            "ember_mask": "radial breakup; grayscale and alpha carry intensity"
        },
        "maps": []
    }
    for kind in kinds:
        filename = f"{kind}_{args.size}.png"
        write_png(args.output / filename, args.size, kind, args.seed)
        manifest["maps"].append(filename)
    (args.output / "manifest.json").write_text(
        json.dumps(manifest, indent=2) + "\n", encoding="utf-8"
    )
    print(f"Generated {len(kinds)} deterministic preview maps in {args.output}")
    print("These files are not Minecraft runtime resources.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
