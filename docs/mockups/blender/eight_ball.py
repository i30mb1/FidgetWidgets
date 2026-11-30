"""The magic 8-ball, rendered in Blender Cycles: a lacquered black ball turning slowly on a dark
table; on one side a white disc with a raised 8, on the other a window of dark glass with a blue
die floating in blue liquid. The lights stay put, so the highlights slide over the lacquer.

blender -b --python eight_ball.py -- <outdir> [frames] [size] [samples]
"""
import math
import os
import sys

import bpy
from mathutils import Vector

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
OUT = argv[0] if argv else os.path.join(os.path.dirname(__file__), 'out_eight')
FRAMES = int(argv[1]) if len(argv) > 1 else 36
SIZE = int(argv[2]) if len(argv) > 2 else 520
SAMPLES = int(argv[3]) if len(argv) > 3 else 96
os.makedirs(OUT, exist_ok=True)

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'
prefs = bpy.context.preferences.addons['cycles'].preferences
prefs.compute_device_type = 'OPTIX'
prefs.get_devices()
for d in prefs.devices:
    d.use = d.type == 'OPTIX'
scene.cycles.device = 'GPU'
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = True
scene.render.resolution_x = SIZE
scene.render.resolution_y = SIZE
scene.render.film_transparent = False
scene.view_settings.view_transform = 'AgX'
scene.view_settings.look = 'AgX - Medium High Contrast'


def mat(name, base, rough=0.3, metal=0.0, coat=0.0, coat_rough=0.03, trans=0.0, ior=1.45, emit=None, emit_strength=0.0, alpha=1.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = (*base, 1)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Metallic'].default_value = metal
    b.inputs['Coat Weight'].default_value = coat
    b.inputs['Coat Roughness'].default_value = coat_rough
    b.inputs['Transmission Weight'].default_value = trans
    b.inputs['IOR'].default_value = ior
    if emit:
        b.inputs['Emission Color'].default_value = (*emit, 1)
        b.inputs['Emission Strength'].default_value = emit_strength
    return m


# ---- the world: a dark warm studio
world = bpy.data.worlds.new('w')
scene.world = world
world.use_nodes = True
world.node_tree.nodes['Background'].inputs['Color'].default_value = (0.006, 0.006, 0.008, 1)
world.node_tree.nodes['Background'].inputs['Strength'].default_value = 1.0

# ---- the table: dark, slightly glossy, fading into the dark
bpy.ops.mesh.primitive_plane_add(size=30, location=(0, 0, 0))
table = bpy.context.object
table.data.materials.append(mat('table', (0.012, 0.011, 0.012), rough=0.35))

# ---- the ball
bpy.ops.mesh.primitive_uv_sphere_add(segments=128, ring_count=64, radius=1.0, location=(0, 0, 1.0))
ball = bpy.context.object
bpy.ops.object.shade_smooth()
ball.data.materials.append(mat('lacquer', (0.008, 0.008, 0.01), rough=0.25, coat=1.0, coat_rough=0.02))
pivot = bpy.data.objects.new('pivot', None)
scene.collection.objects.link(pivot)
pivot.location = (0, 0, 1.0)
ball.parent = pivot
ball.location = (0, 0, 0)

def cap(name, direction, radius, offset, material):
    """A spherical cap on the ball facing `direction` (+1: +Y, -1: -Y): a slightly bigger sphere cut by a cylinder."""
    bpy.ops.mesh.primitive_uv_sphere_add(segments=128, ring_count=64, radius=1.0 + offset, location=(0, 0, 0))
    c = bpy.context.object
    c.name = name
    bpy.ops.object.shade_smooth()
    bpy.ops.mesh.primitive_cylinder_add(vertices=96, radius=radius, depth=2.0, location=(0, direction * 1.0, 0), rotation=(math.radians(90), 0, 0))
    cut = bpy.context.object
    mod = c.modifiers.new('cut', 'BOOLEAN')
    mod.operation = 'INTERSECT'
    mod.object = cut
    bpy.context.view_layer.objects.active = c
    bpy.ops.object.modifier_apply(modifier='cut')
    bpy.data.objects.remove(cut)
    c.data.materials.append(material)
    c.parent = pivot
    return c

# the white disc with the 8 on the front (-Y), following the ball's curve
disc = cap('disc', -1, 0.44, 0.004, mat('white', (0.85, 0.85, 0.83), rough=0.18, coat=0.8, coat_rough=0.02))
bpy.ops.object.text_add(location=(0, -1.02, 0), rotation=(math.radians(90), 0, 0))
eight = bpy.context.object
eight.data.body = '8'
eight.data.align_x = 'CENTER'
eight.data.align_y = 'CENTER'
eight.data.size = 0.6
eight.data.extrude = 0.01
eight.data.resolution_u = 24
bpy.ops.object.convert(target='MESH')
eight = bpy.context.object
sw = eight.modifiers.new('wrap', 'SHRINKWRAP')
sw.target = disc
sw.wrap_method = 'PROJECT'
sw.use_project_y = True
sw.use_negative_direction = True
sw.offset = 0.006
eight.data.materials.append(mat('ink', (0.01, 0.01, 0.012), rough=0.25, coat=0.6))
eight.parent = pivot

# the window on the back (+Y): a deep blue glossy disc with a glowing triangle on it
win = cap('window', 1, 0.37, 0.004, mat('window', (0.01, 0.04, 0.3), rough=0.2, coat=0.4, coat_rough=0.1, emit=(0.03, 0.12, 0.7), emit_strength=0.9))
bpy.ops.mesh.primitive_cylinder_add(vertices=3, radius=0.25, depth=0.01, location=(0, 1.02, 0.02), rotation=(math.radians(90), 0, math.radians(180)))
tri = bpy.context.object
sw2 = tri.modifiers.new('wrap', 'SHRINKWRAP')
sw2.target = win
sw2.wrap_method = 'PROJECT'
sw2.use_project_y = True
sw2.use_negative_direction = True
sw2.use_positive_direction = True
sw2.offset = 0.006
tri.data.materials.append(mat('die', (0.08, 0.25, 1.0), rough=0.3, emit=(0.15, 0.35, 1.0), emit_strength=2.2))
tri.parent = pivot

# ---- lights: a big soft key from upper left, a rim from behind right, a faint fill
def area(name, loc, size, energy, color=(1, 1, 1)):
    d = bpy.data.lights.new(name, 'AREA')
    d.size = size
    d.energy = energy
    d.color = color
    o = bpy.data.objects.new(name, d)
    scene.collection.objects.link(o)
    o.location = loc
    direction = Vector((0, 0, 1.0)) - Vector(loc)
    o.rotation_euler = direction.to_track_quat('-Z', 'Y').to_euler()
    return o

area('key', (-3.2, -3.5, 4.2), 3.0, 900, (1.0, 0.93, 0.85))
area('rim', (3.4, 2.6, 2.2), 1.2, 600, (0.75, 0.85, 1.0))
area('fill', (3.5, -3.0, 1.0), 4.0, 90, (1.0, 1.0, 1.0))

# ---- the camera
cam_data = bpy.data.cameras.new('cam')
cam_data.lens = 70
cam = bpy.data.objects.new('cam', cam_data)
scene.collection.objects.link(cam)
cam.location = (0, -6.4, 2.9)
cam.rotation_euler = (Vector((0, 0, 0.98)) - cam.location).to_track_quat('-Z', 'Y').to_euler()
scene.camera = cam

# ---- render a full turn
for i in range(FRAMES):
    pivot.rotation_euler = (0, 0, math.radians(i * 360.0 / FRAMES))
    scene.render.filepath = os.path.join(OUT, f'{i:03d}.png')
    bpy.ops.render.render(write_still=True)
    print('frame', i, flush=True)
