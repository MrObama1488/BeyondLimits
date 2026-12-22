#!/usr/bin/env python3
"""Generate deterministic cyclic VFX flipbooks for offline art review only."""
from __future__ import annotations
import argparse
import json
import math
import struct
import zlib
from pathlib import Path
from generate_vfx_masks import field_value, png_chunk, PNG_SIGNATURE

KINDS = ("cloud_density", "smoke_erosion", "energy_rim")


def render(kind: str, size: int, seed: int, phase: float) -> bytes:
    rows = bytearray()
    dx = 0.032 * math.sin(phase)
    dy = 0.021 * (math.cos(phase) - 1.0)
    pulse = 0.90 + 0.10 * (0.5 + 0.5 * math.sin(phase - math.pi / 2.0))
    for y in range(size):
        rows.append(0)
        v = y / size
        for x in range(size):
            u = x / size
            if kind in ("cloud_density", "smoke_erosion"):
                gray, alpha = field_value(kind, (u + dx) % 1.0, (v + dy) % 1.0, size, seed)
            else:
                gray, alpha = field_value(kind, u, v, size, seed)
                gray = round(gray * pulse)
            rows.extend((gray, gray, gray, alpha))
    return bytes(rows)


def encode_png(size: int, raw: bytes) -> bytes:
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    return (PNG_SIGNATURE + png_chunk(b"IHDR", header)
            + png_chunk(b"IDAT", zlib.compress(raw, 9))
            + png_chunk(b"IEND", b""))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--size", type=int, default=256)
    parser.add_argument("--frames", type=int, default=24)
    parser.add_argument("--fps", type=int, default=12)
    parser.add_argument("--seed", type=int, default=1488)
    parser.add_argument("--output", type=Path,
                        default=Path(__file__).resolve().parent / "animated-preview")
    args = parser.parse_args()
    if args.size < 64 or args.size > 1024 or args.size & (args.size - 1):
        parser.error("--size must be a power of two from 64 through 1024")
    if not 4 <= args.frames <= 120:
        parser.error("--frames must be between 4 and 120")
    if not 1 <= args.fps <= 60:
        parser.error("--fps must be between 1 and 60")

    args.output.mkdir(parents=True, exist_ok=True)
    manifest = {
        "status": "PREVIEW_ONLY_NOT_RUNTIME",
        "generator": "generate_vfx_flipbooks.py",
        "format": "PNG RGBA8",
        "size": [args.size, args.size],
        "seed": args.seed,
        "frames": args.frames,
        "fps": args.fps,
        "duration_seconds": round(args.frames / args.fps, 4),
        "loop": "cyclic phase sampled over [0, 2*pi)",
        "animation": {
            "cloud_density": "coherent periodic UV advection",
            "smoke_erosion": "coherent periodic UV advection",
            "energy_rim": "low-amplitude cyclic intensity breathing"
        },
        "maps": []
    }
    for kind in KINDS:
        names = []
        first = last = None
        for frame in range(args.frames):
            phase = 2.0 * math.pi * frame / args.frames
            raw = render(kind, args.size, args.seed, phase)
            if frame == 0:
                first = raw
            if frame == args.frames - 1:
                last = raw
            filename = f"{kind}_{frame:03d}.png"
            (args.output / filename).write_bytes(encode_png(args.size, raw))
            names.append(filename)
        assert first is not None and last is not None
        delta = sum(abs(first[i] - last[i]) for i in range(0, len(first), 4))
        manifest["maps"].append({
            "name": kind,
            "frames": names,
            "last_to_first_mean_channel_delta": round(delta / (len(first) // 4), 3)
        })
    (args.output / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Generated {len(KINDS)} cyclic flipbooks ({args.frames} frames each) in {args.output}")
    print("Preview only: no Minecraft runtime texture animation is implied.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
