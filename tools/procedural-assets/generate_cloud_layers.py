#!/usr/bin/env python3
"""Generate layered, cyclic cloud-volume flipbooks for offline VFX art review.

RGBA channels carry separate density scales; this is a texture-authoring preview,
not a volumetric renderer or Minecraft runtime asset.
"""
from __future__ import annotations
import argparse
import json
import math
import struct
import zlib
from pathlib import Path
from generate_vfx_masks import fbm, clamp01, png_chunk, PNG_SIGNATURE


def smoothstep(a: float, b: float, x: float) -> float:
    t = clamp01((x - a) / (b - a))
    return t * t * (3.0 - 2.0 * t)


def sample(u: float, v: float, size: int, seed: int, phase: float) -> tuple[int, int, int, int]:
    # Integer phase frequencies guarantee exact closure after a full cycle.
    macro_u = (u + 0.035 * math.sin(phase)) % 1.0
    macro_v = (v + 0.022 * math.cos(phase)) % 1.0
    mid_u = (u + 0.018 * math.sin(2.0 * phase + 0.7)) % 1.0
    mid_v = (v + 0.014 * math.cos(2.0 * phase + 0.7)) % 1.0
    fine_u = (u + 0.008 * math.sin(3.0 * phase + 1.1)) % 1.0
    fine_v = (v + 0.008 * math.cos(3.0 * phase + 1.1)) % 1.0

    # Low-frequency domain warp creates broad travelling folds.
    warp_x = fbm(macro_u, macro_v, size, seed + 101, 3) - 0.5
    warp_y = fbm((macro_u + 0.37) % 1.0, (macro_v + 0.19) % 1.0,
                 size, seed + 211, 3) - 0.5
    warped_u = (macro_u + warp_x * 0.075) % 1.0
    warped_v = (macro_v + warp_y * 0.075) % 1.0

    broad = fbm(warped_u, warped_v, size, seed + 307, 4)
    mid = fbm(mid_u, mid_v, size, seed + 401, 5)
    fine = fbm(fine_u, fine_v, size, seed + 503, 6)
    ridge = 1.0 - abs(2.0 * fbm((mid_u + 0.23) % 1.0,
                               (mid_v + 0.61) % 1.0,
                               size, seed + 601, 4) - 1.0)

    # Broad mass, secondary folds, fine breakup and a separate erosion mask.
    density = smoothstep(0.31, 0.72, 0.72 * broad + 0.28 * mid)
    folds = smoothstep(0.25, 0.76, 0.58 * mid + 0.27 * broad + 0.15 * ridge)
    turbulence = smoothstep(0.22, 0.80, 0.68 * fine + 0.32 * mid)
    erosion = smoothstep(0.30, 0.78, 0.62 * fine + 0.38 * ridge)
    return tuple(round(255 * clamp01(x)) for x in
                 (density, folds, turbulence, erosion))


def render(size: int, seed: int, phase: float) -> bytes:
    raw = bytearray()
    for y in range(size):
        raw.append(0)
        v = y / size
        for x in range(size):
            raw.extend(sample(x / size, v, size, seed, phase))
    return bytes(raw)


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
                        default=Path(__file__).resolve().parent / "cloud-layer-preview")
    args = parser.parse_args()
    if args.size < 64 or args.size > 1024 or args.size & (args.size - 1):
        parser.error("--size must be a power of two from 64 through 1024")
    if not 4 <= args.frames <= 120:
        parser.error("--frames must be between 4 and 120")
    if not 1 <= args.fps <= 60:
        parser.error("--fps must be between 1 and 60")

    args.output.mkdir(parents=True, exist_ok=True)
    names = []
    first = last = None
    for frame in range(args.frames):
        phase = 2.0 * math.pi * frame / args.frames
        raw = render(args.size, args.seed, phase)
        if frame == 0:
            first = raw
        if frame == args.frames - 1:
            last = raw
        filename = f"cloud_volume_{frame:03d}.png"
        (args.output / filename).write_bytes(encode_png(args.size, raw))
        names.append(filename)
    assert first is not None and last is not None
    seam_delta = sum(abs(first[i] - last[i]) for i in range(len(first))) / len(first)
    manifest = {
        "status": "PREVIEW_ONLY_NOT_RUNTIME",
        "generator": "generate_cloud_layers.py",
        "format": "PNG RGBA8",
        "size": [args.size, args.size],
        "seed": args.seed,
        "frames": args.frames,
        "fps": args.fps,
        "duration_seconds": round(args.frames / args.fps, 4),
        "loop": "periodic multi-frequency advection sampled over [0, 2*pi)",
        "channels": {
            "R": "broad cloud mass / low-frequency density",
            "G": "secondary travelling folds",
            "B": "fine turbulent breakup",
            "A": "independent erosion detail"
        },
        "deformation": "low-frequency domain warp with independent cyclic motion scales",
        "last_to_first_mean_channel_delta": round(seam_delta, 6),
        "frames_list": names
    }
    (args.output / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n",
                                               encoding="utf-8")
    print(f"Generated {len(names)} layered cloud frames in {args.output}")
    print("Offline preview only; no runtime texture integration is implied.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
