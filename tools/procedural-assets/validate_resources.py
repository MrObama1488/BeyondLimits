#!/usr/bin/env python3
"""Validate Beyond Limits block/item model resources without external packages."""
from __future__ import annotations

import json
import struct
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/beyondlimits"
MODEL_ROOT = ASSETS / "models"
TEXTURE_ROOT = ASSETS / "textures"
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


class Validation:
    def __init__(self) -> None:
        self.errors: list[str] = []
        self.models = 0
        self.blockstates = 0
        self.textures = 0

    def error(self, path: Path, message: str) -> None:
        self.errors.append(f"{path.relative_to(ROOT)}: {message}")


def read_json(path: Path, report: Validation):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        report.error(path, f"invalid JSON: {exc}")
        return None


def png_info(path: Path):
    data = path.read_bytes()
    if len(data) < 33 or data[:8] != PNG_SIGNATURE:
        raise ValueError("invalid or truncated PNG")
    length = struct.unpack(">I", data[8:12])[0]
    kind = data[12:16]
    if length != 13 or kind != b"IHDR":
        raise ValueError("missing canonical PNG IHDR")
    width, height, depth, color, compression, filtering, interlace = struct.unpack(
        ">IIBBBBB", data[16:29]
    )
    if width == 0 or height == 0:
        raise ValueError("zero-sized image")
    if depth not in (1, 2, 4, 8, 16) or color not in (0, 2, 3, 4, 6):
        raise ValueError("unsupported PNG bit depth or color type")
    if compression != 0 or filtering != 0 or interlace not in (0, 1):
        raise ValueError("invalid PNG header parameters")
    if zlib.crc32(data[12:29]) & 0xFFFFFFFF != struct.unpack(">I", data[29:33])[0]:
        raise ValueError("IHDR CRC mismatch")
    return width, height, depth, color


def model_path(location: str) -> Path | None:
    namespace, separator, name = location.partition(":")
    if not separator:
        namespace, name = "minecraft", location
    if namespace != "beyondlimits":
        return None
    return MODEL_ROOT / (name + ".json")


def texture_path(location: str) -> Path | None:
    namespace, separator, name = location.partition(":")
    if not separator:
        namespace, name = "minecraft", location
    if namespace != "beyondlimits":
        return None
    return TEXTURE_ROOT / (name + ".png")


def validate_model(path: Path, report: Validation, seen: set[Path]) -> None:
    if path in seen:
        return
    seen.add(path)
    model = read_json(path, report)
    if not isinstance(model, dict):
        return
    report.models += 1

    parent = model.get("parent")
    if isinstance(parent, str):
        parent_file = model_path(parent)
        if parent_file is not None:
            if not parent_file.is_file():
                report.error(path, f"missing parent model {parent}")
            else:
                validate_model(parent_file, report, seen)

    textures = model.get("textures", {})
    if not isinstance(textures, dict):
        report.error(path, "textures must be an object")
        textures = {}

    for key, value in textures.items():
        if not isinstance(value, str):
            report.error(path, f"texture {key!r} must be a string")
            continue
        if value.startswith("#"):
            if value[1:] not in textures:
                report.error(path, f"unresolved texture variable {value}")
            continue
        image = texture_path(value)
        if image is not None and not image.is_file():
            report.error(path, f"missing texture {value}")

    elements = model.get("elements", [])
    if not isinstance(elements, list):
        report.error(path, "elements must be an array")
        return
    for index, element in enumerate(elements):
        if not isinstance(element, dict):
            report.error(path, f"element {index} must be an object")
            continue
        start, end = element.get("from"), element.get("to")
        if not (isinstance(start, list) and isinstance(end, list)
                and len(start) == 3 and len(end) == 3):
            report.error(path, f"element {index} has invalid from/to vectors")
            continue
        try:
            if any(float(a) > float(b) for a, b in zip(start, end)):
                report.error(path, f"element {index} has inverted bounds")
            if any(float(v) < -16.0 or float(v) > 32.0 for v in start + end):
                report.error(path, f"element {index} exceeds conservative model bounds [-16, 32]")
        except (TypeError, ValueError):
            report.error(path, f"element {index} has non-numeric bounds")

        faces = element.get("faces", {})
        if not isinstance(faces, dict):
            report.error(path, f"element {index} faces must be an object")
            continue
        for face_name, face in faces.items():
            if not isinstance(face, dict):
                report.error(path, f"element {index} face {face_name} is invalid")
                continue
            reference = face.get("texture")
            if not isinstance(reference, str):
                report.error(path, f"element {index} face {face_name} has no texture")
            elif reference.startswith("#") and reference[1:] not in textures:
                report.error(path, f"element {index} face {face_name} has unresolved {reference}")
            elif not reference.startswith("#"):
                image = texture_path(reference)
                if image is not None and not image.is_file():
                    report.error(path, f"element {index} face {face_name} missing texture {reference}")
            uv = face.get("uv")
            if uv is not None:
                if not (isinstance(uv, list) and len(uv) == 4):
                    report.error(path, f"element {index} face {face_name} has invalid UV")
                else:
                    try:
                        if not all(-64.0 <= float(v) <= 64.0 for v in uv):
                            report.error(path, f"element {index} face {face_name} UV outside [-64, 64]")
                    except (TypeError, ValueError):
                        report.error(path, f"element {index} face {face_name} has non-numeric UV")


def main() -> int:
    report = Validation()
    seen: set[Path] = set()

    for path in sorted(MODEL_ROOT.rglob("*.json")):
        validate_model(path, report, seen)

    blockstate_root = ASSETS / "blockstates"
    for path in sorted(blockstate_root.rglob("*.json")):
        data = read_json(path, report)
        if not isinstance(data, dict):
            continue
        report.blockstates += 1
        locations: list[str] = []
        variants = data.get("variants", {})
        if isinstance(variants, dict):
            for variant in variants.values():
                if isinstance(variant, dict) and isinstance(variant.get("model"), str):
                    locations.append(variant["model"])
                elif isinstance(variant, list):
                    locations.extend(v["model"] for v in variant
                                     if isinstance(v, dict) and isinstance(v.get("model"), str))
        multipart = data.get("multipart", [])
        if isinstance(multipart, list):
            for part in multipart:
                apply = part.get("apply", {}) if isinstance(part, dict) else {}
                if isinstance(apply, dict) and isinstance(apply.get("model"), str):
                    locations.append(apply["model"])
                elif isinstance(apply, list):
                    locations.extend(v["model"] for v in apply
                                     if isinstance(v, dict) and isinstance(v.get("model"), str))
        for location in locations:
            target = model_path(location)
            if target is not None:
                if not target.is_file():
                    report.error(path, f"missing blockstate model {location}")
                else:
                    validate_model(target, report, seen)

    for path in sorted(TEXTURE_ROOT.rglob("*.png")):
        try:
            width, height, depth, color = png_info(path)
            report.textures += 1
            if width > 4096 or height > 4096:
                report.error(path, f"oversized texture {width}x{height}")
        except (OSError, ValueError, struct.error) as exc:
            report.error(path, f"invalid PNG: {exc}")

    print(f"Models checked: {report.models}")
    print(f"Blockstates checked: {report.blockstates}")
    print(f"PNG textures checked: {report.textures}")
    if report.errors:
        print(f"FAILED: {len(report.errors)} issue(s)")
        for issue in report.errors:
            print(f" - {issue}")
        return 1
    print("PASS: resource structure and references are valid")
    return 0


if __name__ == "__main__":
    sys.exit(main())
