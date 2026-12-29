"""Renders the skull frames with Blender's Python module (pip install bpy).

Usage: python3 render.py STL_DIR OUT_DIR [test]
STL_DIR holds the skull bones and teeth from BodyParts3D (see README).
Frames are named f_<jaw>_<yaw>.png.
"""
import glob, math, os, sys
import bpy
from mathutils import Matrix, Vector

stl, out = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2])
test = len(sys.argv) > 3
YAWS = 31          # -60..60 degrees, 4 degree steps
JAWS = [0, 7, 14]  # degrees open
W, H = 336, 434

LOWER = {52748, 55686, 55687, 55692, 55693, 55694, 55695, 55703, 55704, 55705, 55706,
         57140, 57141, 57142, 57143}
CENTER = Vector((0, -92, 1534))
HINGE = Vector((0, -103, 1512))

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene


def bone_material(name, dark, light, rough):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links
    bsdf = n["Principled BSDF"]
    coord = n.new("ShaderNodeTexCoord")
    blotch = n.new("ShaderNodeTexNoise")
    blotch.inputs["Scale"].default_value = 0.045
    blotch.inputs["Detail"].default_value = 8
    blotch.inputs["Roughness"].default_value = 0.65
    l.new(coord.outputs["Object"], blotch.inputs["Vector"])
    ramp = n.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.32
    ramp.color_ramp.elements[0].color = (*dark, 1)
    ramp.color_ramp.elements[1].position = 0.68
    ramp.color_ramp.elements[1].color = (*light, 1)
    l.new(blotch.outputs["Fac"], ramp.inputs["Fac"])
    # Grime gathers in seams and hollows.
    ao = n.new("ShaderNodeAmbientOcclusion")
    ao.inputs["Distance"].default_value = 14
    ao.samples = 4
    l.new(ramp.outputs["Color"], ao.inputs["Color"])
    l.new(ao.outputs["Color"], bsdf.inputs["Base Color"])
    grain = n.new("ShaderNodeTexNoise")
    grain.inputs["Scale"].default_value = 0.35
    grain.inputs["Detail"].default_value = 6
    l.new(coord.outputs["Object"], grain.inputs["Vector"])
    bump = n.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.35
    bump.inputs["Distance"].default_value = 1.2
    l.new(grain.outputs["Fac"], bump.inputs["Height"])
    l.new(bump.outputs["Normal"], bsdf.inputs["Normal"])
    bsdf.inputs["Roughness"].default_value = rough
    return m


bone = bone_material("bone", (0.045, 0.001, 0.002), (0.17, 0.005, 0.008), 0.48)
tooth = bone_material("tooth", (0.20, 0.05, 0.035), (0.36, 0.13, 0.09), 0.3)

head = bpy.data.objects.new("head", None)
jaw = bpy.data.objects.new("jaw", None)
scene.collection.objects.link(head)
scene.collection.objects.link(jaw)
head.location = CENTER
jaw.parent = head
jaw.location = HINGE - CENTER
bpy.context.view_layer.update()

for f in sorted(glob.glob(os.path.join(stl, "FMA*.stl"))):
    fid = int(os.path.basename(f)[3:-4])
    bpy.ops.wm.stl_import(filepath=f)
    o = bpy.context.object
    bpy.ops.object.shade_smooth()
    s = o.modifiers.new("smooth", "SMOOTH")
    s.factor, s.iterations = 0.5, 4
    o.data.materials.append(tooth if 55600 <= fid else bone)
    parent = jaw if fid in LOWER else head
    o.parent = parent
    o.matrix_parent_inverse = parent.matrix_world.inverted()

# Embers deep in the eye sockets.
for x in (-32, 32):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=3.2, location=(x, -143, 1531), segments=32, ring_count=16)
    e = bpy.context.object
    bpy.ops.object.shade_smooth()
    m = bpy.data.materials.new("ember")
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (0, 0, 0, 1)
    b.inputs["Emission Color"].default_value = (1, 0.03, 0.008, 1)
    b.inputs["Emission Strength"].default_value = 7
    e.data.materials.append(m)
    e.parent = head
    e.matrix_parent_inverse = head.matrix_world.inverted()


# A black core so you can't see straight through the nose.
bpy.ops.mesh.primitive_uv_sphere_add(radius=1, location=(0, -112, 1505))
core = bpy.context.object
core.scale = (22, 22, 17)
dark = bpy.data.materials.new("core")
dark.use_nodes = True
dark.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (0.002, 0, 0, 1)
dark.node_tree.nodes["Principled BSDF"].inputs["Roughness"].default_value = 1
core.data.materials.append(dark)
bpy.context.view_layer.update()
core.parent = head
core.matrix_parent_inverse = head.matrix_world.inverted()


def area(loc, size, watts, color):
    d = bpy.data.lights.new("l", "AREA")
    d.size, d.energy, d.color = size, watts, color
    o = bpy.data.objects.new("l", d)
    o.location = CENTER + Vector(loc)
    o.rotation_euler = (-Vector(loc)).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(o)


# Lights stay put while the head turns, so the shading moves across it.
area((-260, -330, 330), 160, 5.5e6, (1, 0.93, 0.86))
area((330, -260, 20), 240, 1.1e6, (1, 0.75, 0.7))
area((200, 330, 200), 220, 1.5e6, (1, 0.45, 0.4))
world = bpy.data.worlds.new("w")
scene.world = world
world.use_nodes = True
world.node_tree.nodes["Background"].inputs[0].default_value = (0.35, 0.3, 0.32, 1)
world.node_tree.nodes["Background"].inputs[1].default_value = 0.25

cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam"))
scene.collection.objects.link(cam)
cam.data.lens = 77
cam.data.clip_end = 5000
cam.location = CENTER + Vector((0, -820, 10))
look = CENTER + Vector((0, 0, -11))
cam.rotation_euler = (look - cam.location).to_track_quat("-Z", "Y").to_euler()
cam.data.sensor_fit = "VERTICAL"
cam.data.sensor_height = 24
scene.camera = cam

r = scene.render
r.engine = "CYCLES"
r.resolution_x, r.resolution_y = W, H
r.film_transparent = True
r.image_settings.file_format = "PNG"
r.image_settings.color_mode = "RGBA"
r.use_persistent_data = True
scene.cycles.samples = 24
scene.cycles.use_denoising = True
scene.view_settings.view_transform = "Standard"

os.makedirs(out, exist_ok=True)
for j, deg in enumerate(JAWS):
    jaw.rotation_euler = (math.radians(deg), 0, 0)
    for y in range(YAWS):
        if test and (j, y) not in ((0, 15), (2, 15), (1, 5), (2, 30)):
            continue
        head.rotation_euler = (math.radians(4), 0, math.radians(-60 + 4 * y))
        r.filepath = os.path.join(out, f"f_{j}_{y:02d}.png")
        bpy.ops.render.render(write_still=True)
