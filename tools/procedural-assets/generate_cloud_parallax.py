#!/usr/bin/env python3
"""Generate deterministic 2.5D atmospheric-cloud depth-plane previews."""
from __future__ import annotations
import argparse, hashlib, json, math, struct, zlib
from pathlib import Path
from generate_vfx_masks import fbm, clamp01, png_chunk, PNG_SIGNATURE

LAYERS = (
    {"name":"background","depth":0.78,"scale":0.96,"center_x":0.43,"center_y":0.43,"radius_x":0.47,"radius_y":0.25,"density":0.48,"drift":0.010,"harmonic":1,"seed_offset":101,"billows":5},
    {"name":"midground","depth":0.48,"scale":1.00,"center_x":0.54,"center_y":0.49,"radius_x":0.41,"radius_y":0.29,"density":0.70,"drift":0.020,"harmonic":2,"seed_offset":307,"billows":7},
    {"name":"foreground","depth":0.20,"scale":1.12,"center_x":0.47,"center_y":0.56,"radius_x":0.34,"radius_y":0.22,"density":0.88,"drift":0.032,"harmonic":3,"seed_offset":509,"billows":9},
)

def smoothstep(a, b, x):
    t = clamp01((x-a)/(b-a))
    return t*t*(3.0-2.0*t)

def wrap(value):
    return value-math.floor(value)

def layer_pixel(u, v, size, seed, phase, layer):
    scale, harmonic, offset = layer["scale"], layer["harmonic"], layer["seed_offset"]
    du = layer["drift"]*math.sin(harmonic*phase)
    dv = layer["drift"]*0.38*math.cos(harmonic*phase+0.6)
    su = wrap((u-layer["center_x"])/scale+0.5+du)
    sv = wrap((v-layer["center_y"])/scale+0.47+dv)
    macro = fbm(su, sv, size, seed+offset, 4)
    medium = fbm(wrap(su+0.19), wrap(sv+0.37), size, seed+offset+43, 5)
    fine = fbm(wrap(su+0.53), wrap(sv+0.11), size, seed+offset+89, 6)
    angle = math.atan2(sv-0.47, (su-0.5)*1.05)
    lobes = 0.045*math.sin(layer["billows"]*angle+0.25*math.sin(harmonic*phase))
    radius = math.sqrt(((su-0.5)/(0.43+lobes))**2+((sv-0.47)/0.29)**2)
    edge_noise = (macro-0.5)*0.22+(fine-0.5)*0.08
    coverage = 1.0-smoothstep(0.91, 1.13, radius+edge_noise)
    field = 0.62*macro+0.27*medium+0.11*fine
    density = smoothstep(0.29, 0.76, field)*coverage*layer["density"]
    value = round(255*clamp01(density))
    alpha = round(255*clamp01(coverage))
    return value, value, value, alpha

def render(size, seed, phase, layer):
    raw = bytearray()
    for y in range(size):
        raw.append(0)
        for x in range(size):
            raw.extend(layer_pixel(x/size, y/size, size, seed, phase, layer))
    return bytes(raw)

def encode_png(size, raw):
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    return PNG_SIGNATURE+png_chunk(b"IHDR", header)+png_chunk(b"IDAT", zlib.compress(raw, 9))+png_chunk(b"IEND", b"")

def write_sequence(output, size, frames, fps, seed):
    output.mkdir(parents=True, exist_ok=True)
    records = []
    for layer in LAYERS:
        folder = output/layer["name"]
        folder.mkdir(parents=True, exist_ok=True)
        names, hashes, first, last = [], [], None, None
        for frame in range(frames):
            phase = 2.0*math.pi*frame/frames
            raw = render(size, seed, phase, layer)
            if frame == 0: first = raw
            if frame == frames-1: last = raw
            name = f'{layer["name"]}_{frame:03d}.png'
            encoded = encode_png(size, raw)
            (folder/name).write_bytes(encoded)
            names.append(name)
            hashes.append(hashlib.sha256(encoded).hexdigest())
        seam = sum(abs(first[i]-last[i]) for i in range(len(first)))/len(first)
        records.append({
            **layer, "texture_format":"PNG RGBA8",
            "channels":{"RGB":"neutral grayscale cloud density; identical channels","A":"independent outer silhouette coverage"},
            "wrap":"clamp", "filtering":"linear; mipmap policy deferred to runtime material owner",
            "frames":names, "sha256":hashes,
            "last_to_first_mean_channel_delta":round(seam, 6)
        })
    manifest = {
        "status":"PREVIEW_ONLY_NOT_RUNTIME", "generator":"generate_cloud_parallax.py",
        "format":"PNG RGBA8", "size":[size,size], "seed":seed,
        "frame_count":frames, "fps":fps, "duration_seconds":round(frames/fps,4),
        "animation":"periodic integer-harmonic drift; deterministic shared phase",
        "composition":"three independent 2.5D atmospheric-cloud depth planes",
        "depth_convention":"0 is near camera; 1 is far; render far-to-near",
        "layers":records,
        "runtime_note":"Offline preview only. Central v1 specifies one RGBA Sampler0 per material; smoke/cloud translucent rendering and runtime integration still require Central/QA acceptance."
    }
    (output/"manifest.json").write_text(json.dumps(manifest, indent=2)+"\n", encoding="utf-8")
    return manifest

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--size", type=int, default=256)
    parser.add_argument("--frames", type=int, default=24)
    parser.add_argument("--fps", type=int, default=12)
    parser.add_argument("--seed", type=int, default=1488)
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parent/"cloud-parallax-preview")
    args = parser.parse_args()
    if args.size < 64 or args.size > 1024 or args.size & (args.size-1): parser.error("--size must be a power of two from 64 through 1024")
    if not 4 <= args.frames <= 120: parser.error("--frames must be between 4 and 120")
    if not 1 <= args.fps <= 60: parser.error("--fps must be between 1 and 60")
    manifest = write_sequence(args.output, args.size, args.frames, args.fps, args.seed)
    print(f'Generated {len(manifest["layers"])} depth layers x {args.frames} frames')
    print(f"Output: {args.output}")
    print("Offline 2.5D preview only; not a runtime or volumetric renderer.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
