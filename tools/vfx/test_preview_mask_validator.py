#!/usr/bin/env python3
"""Regression tests for the central VFX preview-mask validator."""
from __future__ import annotations

import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def load_module(name: str, path: Path):
    spec = importlib.util.spec_from_file_location(name, path)
    if spec is None or spec.loader is None:
        raise RuntimeError(f"Cannot load {path}")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


GENERATOR = load_module(
    "generate_vfx_masks",
    ROOT / "tools" / "procedural-assets" / "generate_vfx_masks.py",
)
VALIDATOR = load_module(
    "validate_preview_masks",
    ROOT / "tools" / "vfx" / "validate_preview_masks.py",
)

KINDS = (
    "cloud_density",
    "smoke_erosion",
    "energy_rim",
    "soft_disc",
    "ember_mask",
)
ALPHA = {
    "cloud_density": "opaque; density is grayscale",
    "smoke_erosion": "opaque; erosion field is grayscale",
    "energy_rim": "opaque; rim intensity is grayscale",
    "soft_disc": "radial falloff; grayscale and alpha carry intensity",
    "ember_mask": "radial breakup; grayscale and alpha carry intensity",
}


def make_preview(directory: Path, size: int = 64, seed: int = 1488) -> None:
    directory.mkdir(parents=True, exist_ok=True)
    for kind in KINDS:
        GENERATOR.write_png(directory / f"{kind}_{size}.png", size, kind, seed)
    manifest = {
        "status": "PREVIEW_ONLY_NOT_RUNTIME",
        "generator": "generate_vfx_masks.py",
        "size": [size, size],
        "format": "PNG RGBA8",
        "seed": seed,
        "color_channels": "neutral grayscale replicated into RGB",
        "alpha": ALPHA,
        "maps": [f"{kind}_{size}.png" for kind in KINDS],
    }
    (directory / "manifest.json").write_text(
        json.dumps(manifest, indent=2) + "\n", encoding="utf-8"
    )


class PreviewMaskValidatorTests(unittest.TestCase):
    def test_accepts_real_generator_output(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp) / "preview-output"
            make_preview(output)
            checked = VALIDATOR.validate(output)
            self.assertEqual(len(checked), 5)

    def test_rejects_runtime_promotion_in_manifest(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp)
            make_preview(output)
            manifest_path = output / "manifest.json"
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
            manifest["status"] = "RUNTIME"
            manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
            with self.assertRaises(VALIDATOR.ValidationError):
                VALIDATOR.validate(output)

    def test_rejects_incorrect_alpha_semantics(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp)
            make_preview(output)
            manifest_path = output / "manifest.json"
            manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
            manifest["alpha"]["soft_disc"] = "opaque"
            manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
            with self.assertRaises(VALIDATOR.ValidationError):
                VALIDATOR.validate(output)

    def test_rejects_corrupted_png_crc(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp)
            make_preview(output)
            image_path = output / "cloud_density_64.png"
            data = bytearray(image_path.read_bytes())
            data[29] ^= 0x01
            image_path.write_bytes(data)
            with self.assertRaises(VALIDATOR.ValidationError):
                VALIDATOR.validate(output)


if __name__ == "__main__":
    unittest.main()
