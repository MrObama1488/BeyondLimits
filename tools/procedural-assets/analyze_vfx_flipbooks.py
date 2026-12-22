#!/usr/bin/env python3
"""Measure temporal continuity of generated VFX PNG flipbooks.

This is a numeric regression aid, not a perceptual flicker detector.
"""
from __future__ import annotations
import argparse
import json
import statistics
from pathlib import Path
from analyze_vfx_masks import read_rgba_png

KINDS = ("cloud_density", "smoke_erosion", "energy_rim")


def frame_delta(a: bytes, b: bytes) -> float:
    if len(a) != len(b):
        raise ValueError("frame byte lengths differ")
    if not a:
        raise ValueError("empty frame")
    return sum(abs(a[i] - b[i]) for i in range(0, len(a), 4)) / (len(a) // 4 * 255.0)


def analyze_sequence(paths: list[Path]) -> dict[str, object]:
    if len(paths) < 4:
        raise ValueError("at least four frames are required")
    frames = []
    dimensions = None
    for path in paths:
        width, height, rgba = read_rgba_png(path)
        if dimensions is None:
            dimensions = (width, height)
        elif dimensions != (width, height):
            raise ValueError(f"{path.name}: inconsistent dimensions")
        for i in range(0, len(rgba), 4):
            if rgba[i] != rgba[i + 1] or rgba[i] != rgba[i + 2]:
                raise ValueError(f"{path.name}: non-grayscale RGB pixel")
        frames.append((path.name, rgba))

    adjacent = [frame_delta(frames[i][1], frames[i + 1][1])
                for i in range(len(frames) - 1)]
    seam = frame_delta(frames[-1][1], frames[0][1])
    median_delta = statistics.median(adjacent)
    max_delta = max(adjacent)
    warnings = []
    if max_delta > max(median_delta * 2.5, median_delta + 0.02):
        warnings.append("one or more adjacent transitions are temporal outliers")
    if seam > max(median_delta * 1.5, median_delta + 0.01):
        warnings.append("last-to-first loop seam is larger than typical frame motion")
    if max(adjacent + [seam]) < 1e-6:
        raise ValueError("all frames are identical; animation is static")

    return {
        "frame_count": len(frames),
        "size": list(dimensions),
        "adjacent_mean_abs_delta": [round(v, 6) for v in adjacent],
        "median_adjacent_delta": round(median_delta, 6),
        "max_adjacent_delta": round(max_delta, 6),
        "loop_seam_delta": round(seam, 6),
        "status": "WARN" if warnings else "PASS",
        "warnings": warnings,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path,
                        default=Path(__file__).resolve().parent / "animated-preview")
    args = parser.parse_args()
    reports, failures = [], []
    for kind in KINDS:
        paths = sorted(args.directory.glob(f"{kind}_[0-9][0-9][0-9].png"))
        if not paths:
            failures.append(f"missing {kind} sequence")
            continue
        expected = [f"{kind}_{i:03d}.png" for i in range(len(paths))]
        actual = [p.name for p in paths]
        if actual != expected:
            failures.append(f"{kind}: frame numbering has gaps or does not start at 000")
            continue
        try:
            report = analyze_sequence(paths)
            report["name"] = kind
            reports.append(report)
        except (OSError, ValueError, zlib_error()) as error:
            failures.append(f"{kind}: {error}")
    status = "FAIL" if failures else ("WARN" if any(r["status"] == "WARN" for r in reports) else "PASS")
    print(json.dumps({"status": status, "sequences": reports, "failures": failures}, indent=2))
    return 1 if failures else (2 if status == "WARN" else 0)


def zlib_error():
    import zlib
    return zlib.error


if __name__ == "__main__":
    raise SystemExit(main())
