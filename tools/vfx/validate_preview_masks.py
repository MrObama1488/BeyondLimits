#!/usr/bin/env python3
"""Validate deterministic VFX mask preview PNGs and their manifest.

This validates source-art integrity only. It does not promote previews to runtime
resources or prove that Minecraft can render them.
"""
from __future__ import annotations

import argparse
import json
import hashlib
import struct
import sys
import zlib
from pathlib import Path

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
EXPECTED_MAPS = (
    "cloud_density",
    "smoke_erosion",
    "energy_rim",
    "soft_disc",
    "ember_mask",
)
OPAQUE_MAPS = {"cloud_density", "smoke_erosion", "energy_rim"}
ALPHA_MATCH_MAPS = {"soft_disc", "ember_mask"}
EXPECTED_ALPHA = {
    "cloud_density": "opaque; density is grayscale",
    "smoke_erosion": "opaque; erosion field is grayscale",
    "energy_rim": "opaque; rim intensity is grayscale",
    "soft_disc": "radial falloff; grayscale and alpha carry intensity",
    "ember_mask": "radial breakup; grayscale and alpha carry intensity",
}


class ValidationError(ValueError):
    """Raised when an image or manifest violates the preview contract."""


def decode_rgba8_png(path: Path) -> tuple[int, int, bytes]:
    data = path.read_bytes()
    if not data.startswith(PNG_SIGNATURE):
        raise ValidationError("invalid PNG signature")

    offset = len(PNG_SIGNATURE)
    chunks: list[bytes] = []
    width = height = 0
    saw_ihdr = saw_iend = saw_idat = False
    idat_closed = False
    stage = 0

    while offset < len(data):
        if offset + 12 > len(data):
            raise ValidationError("truncated PNG chunk")
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 12 + length
        if end > len(data):
            raise ValidationError("PNG chunk exceeds file length")
        payload = data[offset + 8:offset + 8 + length]
        expected_crc = struct.unpack_from(">I", data, offset + 8 + length)[0]
        actual_crc = zlib.crc32(kind + payload) & 0xFFFFFFFF
        if actual_crc != expected_crc:
            raise ValidationError(f"{kind.decode('ascii', 'replace')} CRC mismatch")

        if not saw_ihdr:
            if kind != b"IHDR" or length != 13:
                raise ValidationError("IHDR must be the first chunk and 13 bytes")
            width, height, depth, color, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", payload
            )
            if width < 1 or height < 1 or width > 1024 or height > 1024:
                raise ValidationError("image dimensions must be between 1 and 1024 pixels")
            if depth != 8 or color != 6:
                raise ValidationError("expected 8-bit RGBA PNG")
            if compression != 0 or filtering != 0 or interlace != 0:
                raise ValidationError("expected standard non-interlaced PNG")
            saw_ihdr = True
            stage = 1
        elif kind == b"IHDR":
            raise ValidationError("duplicate IHDR")

        if kind == b"IHDR":
            pass  # The first-chunk and duplicate checks above already validate IHDR.
        elif kind == b"IDAT":
            if stage not in (1, 2) or idat_closed:
                raise ValidationError("IDAT chunks must immediately follow IHDR and be consecutive")
            stage = 2
            saw_idat = True
            chunks.append(payload)
        elif kind == b"IEND":
            if stage != 2:
                raise ValidationError("IEND must immediately follow the IDAT sequence")
            stage = 3
        else:
            raise ValidationError(f"unsupported chunk type: {kind!r}")

        if kind == b"IEND":
            if length != 0:
                raise ValidationError("IEND must be empty")
            saw_iend = True
            offset = end
            break
        offset = end

    if not (saw_ihdr and saw_idat and saw_iend):
        raise ValidationError("missing IHDR, IDAT, or IEND")
    if offset != len(data):
        raise ValidationError("trailing bytes after IEND")

    compressed = b"".join(chunks)
    stride = width * 4
    expected_length = height * (stride + 1)
    decoder = zlib.decompressobj()
    raw = decoder.decompress(compressed, expected_length + 1)
    if len(raw) > expected_length or decoder.unconsumed_tail:
        raise ValidationError("decompressed image exceeds declared dimensions")
    raw += decoder.flush()
    if not decoder.eof or decoder.unused_data or decoder.unconsumed_tail:
        raise ValidationError("invalid or incomplete compressed image stream")
    if len(raw) != expected_length:
        raise ValidationError(
            f"decoded data length mismatch: expected {expected_length}, got {len(raw)}"
        )

    for y in range(height):
        row_start = y * (stride + 1)
        if raw[row_start] != 0:
            raise ValidationError(f"expected generator filter 0 on row {y}")

    return width, height, raw


def validate_pixels(kind: str, raw: bytes, width: int, height: int) -> None:
    stride = width * 4
    for y in range(height):
        row_start = y * (stride + 1) + 1
        for x in range(width):
            i = row_start + x * 4
            red, green, blue, alpha = raw[i:i + 4]
            if red != green or green != blue:
                raise ValidationError(f"pixel ({x},{y}) is not neutral grayscale")
            if kind in OPAQUE_MAPS and alpha != 255:
                raise ValidationError(f"{kind} must be fully opaque")
            if kind in ALPHA_MATCH_MAPS and alpha != red:
                raise ValidationError(f"{kind} alpha must match its grayscale intensity")


def validate(directory: Path) -> list[str]:
    manifest_path = directory / "manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    if not isinstance(manifest, dict):
        raise ValidationError("manifest root must be an object")
    if manifest.get("status") != "PREVIEW_ONLY_NOT_RUNTIME":
        raise ValidationError("manifest must retain PREVIEW_ONLY_NOT_RUNTIME status")
    if manifest.get("format") != "PNG RGBA8":
        raise ValidationError("manifest format must be PNG RGBA8")

    size = manifest.get("size")
    if not (isinstance(size, list) and len(size) == 2
            and all(isinstance(v, int) and not isinstance(v, bool) for v in size)
            and size[0] == size[1] and 64 <= size[0] <= 1024
            and size[0] & (size[0] - 1) == 0):
        raise ValidationError("manifest size must be a square power of two from 64 through 1024")
    if not isinstance(manifest.get("seed"), int) or isinstance(manifest.get("seed"), bool):
        raise ValidationError("manifest seed must be an integer")

    maps = manifest.get("maps")
    expected_names = [f"{kind}_{size[0]}.png" for kind in EXPECTED_MAPS]
    if maps != expected_names:
        raise ValidationError(f"manifest maps must exactly match {expected_names}")

    if manifest.get("color_channels") != "neutral grayscale replicated into RGB":
        raise ValidationError("manifest color_channels does not match the generator contract")
    alpha = manifest.get("alpha")
    if alpha != EXPECTED_ALPHA:
        raise ValidationError("manifest alpha semantics do not match the generator contract")

    checked: list[str] = []
    for kind, filename in zip(EXPECTED_MAPS, expected_names):
        path = directory / filename
        if not path.is_file():
            raise ValidationError(f"missing map: {filename}")
        width, height, raw = decode_rgba8_png(path)
        if (width, height) != tuple(size):
            raise ValidationError(
                f"{filename} dimensions are {width}x{height}, expected {size[0]}x{size[1]}"
            )
        validate_pixels(kind, raw, width, height)
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        checked.append(f"{filename} (sha256 {digest[:16]})")

    unexpected = sorted(
        p.name for p in directory.glob("*.png") if p.name not in expected_names
    )
    if unexpected:
        raise ValidationError(f"unexpected PNG files: {', '.join(unexpected)}")
    return checked


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "directory",
        nargs="?",
        type=Path,
        default=Path("tools/procedural-assets/preview-output"),
        help="directory containing manifest.json and the five generated PNGs",
    )
    args = parser.parse_args()
    try:
        checked = validate(args.directory)
    except (OSError, UnicodeError, json.JSONDecodeError, ValidationError, struct.error,
            zlib.error) as exc:
        print(f"FAIL: {exc}", file=sys.stderr)
        return 1

    print(f"PASS: validated {len(checked)} VFX preview maps")
    for filename in checked:
        print(f" - {filename}")
    print("NOTE: source-art validation only; these files are not runtime resources.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
