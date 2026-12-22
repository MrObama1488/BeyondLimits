"""Beyond Limits VFX 2.0 — procedural cloud silhouette source.

Run with Blender 4.x:
    blender --background --python tools/blender/generate_vfx_cloud_forms.py

Outputs:
    build/vfx/cloud_crown.glb
    build/vfx/smoke_column.glb

These are art-source meshes, not Minecraft runtime assets. Runtime integration
must wait for Central Development's approved mesh/material input contract.
"""
from pathlib import Path
import math
import random

import bpy
from mathutils import Vector

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "build" / "vfx"
SEED = 204812
random.seed(SEED)


def clear_scene():
    bpy.ops.object.select_all(action="SELECT")
    bpy.ops.object.delete(use_global=False)
    for datablocks in (bpy.data.meshes, bpy.data.metaballs, bpy.data.materials):
        # Keep datablocks only when Blender still has users.
        for block in list(datablocks):
            if block.users == 0:
                datablocks.remove(block)


def make_material(name, color, roughness=0.82, emission=0.0):
    mat = bpy.data.materials.new(name)
    mat.diffuse_color = (*color, 1.0)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    if bsdf:
        bsdf.inputs["Base Color"].default_value = (*color, 1.0)
        bsdf.inputs["Roughness"].default_value = roughness
        if "Emission Color" in bsdf.inputs:
            bsdf.inputs["Emission Color"].default_value = (*color, 1.0)
            bsdf.inputs["Emission Strength"].default_value = emission
    return mat


def metaball_form(name, elements, resolution=0.16, threshold=0.62):
    # Keep only the newly created field selected during conversion. Without this,
    # Blender may also act on a previously generated mesh in the same scene.
    bpy.ops.object.select_all(action="DESELECT")
    data = bpy.data.metaballs.new(name + "_field")
    data.resolution = resolution
    data.render_resolution = resolution * 0.72
    data.threshold = threshold
    obj = bpy.data.objects.new(name + "_field", data)
    bpy.context.collection.objects.link(obj)

    for position, radius in elements:
        element = data.elements.new()
        element.co = Vector(position)
        element.radius = radius
        element.stiffness = 2.0

    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    bpy.ops.object.convert(target="MESH")
    mesh_obj = bpy.context.object
    mesh_obj.name = name
    mesh_obj.data.name = name + "_mesh"

    # Smooth shading preserves soft silhouettes under future lighting.
    for polygon in mesh_obj.data.polygons:
        polygon.use_smooth = True

    # Generate a stable UV layer for a future textured material path.
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(island_margin=0.025)
    bpy.ops.object.mode_set(mode="OBJECT")
    return mesh_obj


def build_cloud_crown():
    elements = []
    # Broad central crown mass.
    elements.append(((0.0, 0.0, 7.0), 3.1))
    # Uneven outer lobes avoid a perfect torus / repeated-sphere silhouette.
    for i in range(13):
        angle = math.tau * i / 13 + random.uniform(-0.13, 0.13)
        radial = random.uniform(2.15, 3.15)
        z = 6.75 + random.uniform(-0.42, 0.52)
        radius = random.uniform(1.05, 1.72)
        x = math.cos(angle) * radial
        y = math.sin(angle) * radial * 0.78
        elements.append(((x, y, z), radius))

    # Underside roll: a broken, asymmetrical arc rather than a clean ring.
    for i in range(9):
        angle = math.tau * i / 9 + 0.18
        radial = random.uniform(1.8, 2.55)
        z = 5.55 + random.uniform(-0.25, 0.22)
        radius = random.uniform(0.82, 1.18)
        elements.append(((math.cos(angle) * radial,
                          math.sin(angle) * radial * 0.76, z), radius))

    # Small top lobes add a soft irregular crown profile.
    for i in range(5):
        angle = math.tau * i / 5 + 0.37
        radial = random.uniform(0.55, 1.55)
        elements.append(((math.cos(angle) * radial,
                          math.sin(angle) * radial * 0.7,
                          random.uniform(8.15, 8.75)),
                         random.uniform(0.72, 1.12)))

    return metaball_form("BL_Cloud_Crown", elements, 0.13, 0.66)


def build_smoke_column():
    elements = []
    # Tapered lower stem with a slight deterministic lateral drift.
    for i in range(9):
        z = 0.55 + i * 0.57
        drift = math.sin(i * 0.43) * 0.24
        radius = 0.88 + 0.13 * math.sin(i * 0.71)
        elements.append(((drift, 0.0, z), radius))

    # Three broad, irregular rolling shoulders blend toward the crown.
    for i in range(8):
        angle = math.tau * i / 8
        z = 5.15 + random.uniform(-0.28, 0.42)
        radial = random.uniform(0.62, 1.02)
        elements.append(((math.cos(angle) * radial,
                          math.sin(angle) * radial * 0.82, z),
                         random.uniform(0.82, 1.18)))
    return metaball_form("BL_Smoke_Column", elements, 0.14, 0.68)


def export_glb(obj, path):
    bpy.ops.object.select_all(action="DESELECT")
    obj.select_set(True)
    bpy.context.view_layer.objects.active = obj
    bpy.ops.export_scene.gltf(
        filepath=str(path),
        export_format="GLB",
        use_selection=True,
        export_apply=True,
    )


def main():
    clear_scene()
    OUTPUT.mkdir(parents=True, exist_ok=True)

    crown = build_cloud_crown()
    crown.data.materials.append(make_material(
        "BL_Cloud_Reference_Material", (0.20, 0.23, 0.27), 0.94
    ))
    export_glb(crown, OUTPUT / "cloud_crown.glb")

    column = build_smoke_column()
    column.data.materials.append(make_material(
        "BL_Smoke_Reference_Material", (0.13, 0.15, 0.18), 0.98
    ))
    export_glb(column, OUTPUT / "smoke_column.glb")


if __name__ == "__main__":
    main()
