#!/usr/bin/env python3
"""Generate stylized, non-physical atmospheric cloud silhouettes for VFX previews.

This creates artistic density masks only; it is not a physical event simulator,
volumetric renderer, or Minecraft runtime asset.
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


def ellipse_field(x: float, y: float, cx: float, cy: float,
                  rx: float, ry: float) -> float:
    # Approximate signed distance, negative inside.
    nx, ny = (x - cx) / rx, (y - cy) / ry
    return (math.sqrt(nx * nx + ny * ny) - 1.0) * min(rx, ry)


def silhouette_fields(u: float, v: float, seed: int, phase: float) -> tuple[float, float, float, float]:
    # Artistic cloud crown: broad cap with irregular lobes and a narrower neck.
    angle = math.atan2((v - 0.39) / 0.24, (u - 0.5) / 0.43)
    lobe = (0.020 * math.sin(7.0 * angle + 0.35 * math.sin(phase))
            + 0.010 * math.sin(11.0 * angle - 0.6))
    cap_rx = 0.405 + lobe
    cap_ry = 0.205 + 0.010 * math.sin(5.0 * angle + 0.8)
    cap = ellipse_field(u, v, 0.5, 0.405, cap_rx, cap_ry)

    # Neck/column joins the cap with a soft overlap; its width has gentle folds.
    column_width = 0.112 + 0.012 * math.sin(v * 19.0 + phase * 0.5)
    column = ellipse_field(u, v, 0.5 + 0.012 * math.sin(v * 8.0 + phase),
                           0.705, column_width, 0.315)
    signed = min(cap, column)

    broad_noise = fbm((u + 0.012 * math.sin(phase)) % 1.0,
                      (v + 0.009 * math.cos(phase)) % 1.0,
                      256, seed + 17, 4)
    fine_noise = fbm((u + 0.006 * math.sin(2.0 * phase + 0.4)) % 1.0,
                     (v + 0.006 * math.cos(2.0 * phase + 0.4)) % 1.0,
                     256, seed + 71, 5)
    edge_warp = (broad_noise - 0.5) * 0.050 + (fine_noise - 0.5) * 0.018
    coverage = 1.0 - smoothstep(-0.012, 0.018, signed + edge_warp)

    # Internal billow structure is kept separate from outer coverage.
    billow = smoothstep(0.27, 0.75, 0.62 * broad_noise + 0.38 * fine_noise)
    edge_detail = smoothstep(0.22, 0.78, fine_noise)
    interior = coverage * (0.58 + 0.42 * billow)
    return interior, billow, edge_detail, coverage


def render(size: int, seed: int, phase: float) -> bytes:
    raw = bytearray()
    for y in range(size):
        raw.append(0)
        v = y / size
        for x in range(size):
            fields = silhouette_fields(x / size, v, seed, phase)
            raw.extend(round(255 * clamp01(value)) for value in fields)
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
                        default=Path(__file__).resolve().parent / "cloud-silhouette-preview")
    args = parser.parse_args()
    if args.size < 64 or args.size > 1024 or args.size & (args.size - 1):
        parser.error("--size must be a power of two from 64 through 1024")
    if not 4 <= args.frames <= 120:
        parser.error("--frames must be between 4 and 120")
    if not 1 <= args.fps <= 60:
        parser.error("--fps must be between 1 and 60")

    args.output.mkdir(parents=True, exist_ok=True)
    names = []
    for frame in range(args.frames):
        phase = 2.0 * math.pi * frame / args.frames
        name = f"cloud_silhouette_{frame:03d}.png"
        (args.output / name).write_bytes(encode_png(
            args.size, render(args.size, args.seed, phase)))
        names.append(name)
    manifest = {
        "status": "PREVIEW_ONLY_NOT_RUNTIME",
        "generator": "generate_cloud_silhouette.py",
        "format": "PNG RGBA8",
        "size": [args.size, args.size],
        "seed": args.seed,
        "frames": args.frames,
        "fps": args.fps,
        "duration_seconds": round(args.frames / args.fps, 4),
        "shape": "stylized broad crown, soft neck and irregular perimeter",
        "channels": {
            "R": "interior density",
            "G": "large billow structure",
            "B": "fine edge breakup detail",
            "A": "outer silhouette coverage"
        },
        "motion": "subtle periodic edge deformation; no per-frame reseeding",
        "frames_list": names
    }
    (args.output / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n",
                                               encoding="utf-8")
    print(f"Generated {len(names)} stylized cloud silhouette frames in {args.output}")
    print("Offline art preview only; not a physical simulation or runtime asset.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
