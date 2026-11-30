"""A little toy island in a calm turquoise sea that grows in stages (atlas board 29), Cycles.

blender -b --python island.py -- <outdir> <stage 0..4> [frames] [w] [h] [samples]
"""
import math
import os
import random
import sys

import bpy
from mathutils import Vector

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
OUT = argv[0]
STAGE = int(argv[1]) if len(argv) > 1 else 4
FRAMES = int(argv[2]) if len(argv) > 2 else 1
W = int(argv[3]) if len(argv) > 3 else 1040
H = int(argv[4]) if len(argv) > 4 else 520
SAMPLES = int(argv[5]) if len(argv) > 5 else 96
os.makedirs(OUT, exist_ok=True)
random.seed(7)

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
scene.render.resolution_x = W
scene.render.resolution_y = H
scene.view_settings.view_transform = 'AgX'
scene.view_settings.look = 'AgX - Medium High Contrast'
scene.view_settings.exposure = -0.35


def mat(name, color, rough=0.6, emit=None, strength=0.0, trans=0.0, coat=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = (*color, 1)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Transmission Weight'].default_value = trans
    b.inputs['Coat Weight'].default_value = coat
    if emit:
        b.inputs['Emission Color'].default_value = (*emit, 1)
        b.inputs['Emission Strength'].default_value = strength
    return m


def srgb(h):
    h = h.lstrip('#')
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(((x + 0.055) / 1.055) ** 2.4 if x > 0.04045 else x / 12.92 for x in c)


def flat(obj):
    for p in obj.data.polygons:
        p.use_smooth = False


def smooth(obj):
    for p in obj.data.polygons:
        p.use_smooth = True


# ---- sky and sun
world = bpy.data.worlds.new('w')
scene.world = world
world.use_nodes = True
nt = world.node_tree
sky = nt.nodes.new('ShaderNodeTexSky')
try:
    sky.sky_type = 'NISHITA'
    sky.sun_elevation = math.radians(28)
    sky.sun_rotation = math.radians(135)
    sky.air_density = 1.2
except Exception:
    pass
nt.links.new(sky.outputs['Color'], nt.nodes['Background'].inputs['Color'])
nt.nodes['Background'].inputs['Strength'].default_value = 0.22
sun_d = bpy.data.lights.new('sun', 'SUN')
sun_d.energy = 3.6
sun_d.angle = math.radians(3)
sun_d.color = srgb('#fff1dc')
sun = bpy.data.objects.new('sun', sun_d)
scene.collection.objects.link(sun)
sun.rotation_euler = (math.radians(40), 0, math.radians(-125))

# ---- the sea: an ocean surface, turquoise, glossy
bpy.ops.mesh.primitive_plane_add(size=2, location=(0, 0, 0))
sea = bpy.context.object
oc = sea.modifiers.new('ocean', 'OCEAN')
oc.geometry_mode = 'GENERATE'
oc.size = 1.0
oc.spatial_size = 24
oc.resolution = 10
oc.wave_scale = 0.25
oc.choppiness = 0.6
oc.wind_velocity = 6
oc.repeat_x = 1
oc.repeat_y = 1
sea_m = mat('sea', srgb('#0f8fa3'), rough=0.12, coat=0.0)
b = sea_m.node_tree.nodes['Principled BSDF']
b.inputs['Transmission Weight'].default_value = 0.55
b.inputs['IOR'].default_value = 1.33
sea.data.materials.append(sea_m)
smooth(sea)
# a sandy sea floor under the shallows, lit through the water
bpy.ops.mesh.primitive_plane_add(size=40, location=(0, 0, -0.35))
floor = bpy.context.object
floor.data.materials.append(mat('floor', srgb('#0a4f66'), rough=0.9))
# the shallows: a pale sandy shelf round the island that shows turquoise through the water
bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=24, radius=1, location=(0, 0, -0.32))
shelf = bpy.context.object
shelf.scale = (4.6, 3.9, 0.3)
shelf.data.materials.append(mat('shelf', srgb('#e6d3a0'), rough=0.9))
smooth(shelf)

# ---- the island: a sand mound and a grass cap
def mound(name, r, h, color, z0, seed, rough=0.85, segs=40):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=segs, ring_count=segs // 2, radius=1, location=(0, 0, z0))
    o = bpy.context.object
    o.name = name
    o.scale = (r, r * 0.86, h)
    rnd = random.Random(seed)
    for v in o.data.vertices:
        a = math.atan2(v.co.y, v.co.x)
        k = 1 + 0.08 * math.sin(a * 3 + seed) + 0.05 * math.sin(a * 7 + seed * 2) + rnd.uniform(-0.015, 0.015)
        v.co.x *= k
        v.co.y *= k
    o.data.materials.append(mat(name, color, rough=rough))
    smooth(o)
    bpy.ops.object.transform_apply(scale=True)
    return o

size = [0.7, 1.0, 1.25, 1.45, 1.6][STAGE]
mound('sand', 2.3 * size, 0.55, srgb('#efc98a'), -0.12, 1)
if STAGE >= 1:
    mound('grass', 1.85 * size, 0.62, srgb('#4fae3e'), -0.08, 2, rough=0.95)
# the wet ring where the sand meets the sea


# ---- props
def tree(x, y, s, col):
    z = 0.45 * min(1.0, size)
    bpy.ops.mesh.primitive_cylinder_add(vertices=8, radius=0.06 * s, depth=0.5 * s, location=(x, y, z + 0.22 * s))
    t = bpy.context.object
    t.data.materials.append(mat('trunk', srgb('#8a5a32'), rough=0.9))
    for k, (dz, r) in enumerate(((0.55, 0.32), (0.78, 0.25), (0.95, 0.16))):
        bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=1, radius=r * s, location=(x + random.uniform(-0.03, 0.03), y, z + dz * s))
        c = bpy.context.object
        c.scale = (1, 1, 0.85)
        c.data.materials.append(mat('leaf', col if k % 2 == 0 else tuple(v * 0.85 for v in col), rough=0.8))
        flat(c)

def palm(x, y, s, lean=0.25):
    z = 0.4 * min(1.0, size)
    pts = []
    for i in range(6):
        u = i / 5
        pts.append(Vector((x + lean * u * u * s, y, z + u * 1.1 * s)))
    for i in range(5):
        a, b2 = pts[i], pts[i + 1]
        mid = (a + b2) / 2
        bpy.ops.mesh.primitive_cylinder_add(vertices=8, radius=0.05 * s * (1 - i * 0.08), depth=(b2 - a).length * 1.05, location=mid)
        c = bpy.context.object
        c.rotation_euler = (b2 - a).to_track_quat('Z', 'Y').to_euler()
        c.data.materials.append(mat('palmtrunk', srgb('#a0733f'), rough=0.9))
    top = pts[-1]
    for k in range(7):
        a = k / 7 * math.tau
        bpy.ops.mesh.primitive_cone_add(vertices=4, radius1=0.12 * s, radius2=0.0, depth=0.75 * s, location=(top.x + math.cos(a) * 0.3 * s, top.y + math.sin(a) * 0.3 * s, top.z - 0.08 * s))
        lf = bpy.context.object
        lf.rotation_euler = (math.radians(105) * math.sin(a + 1.57) * 0 + math.radians(70), 0, a + math.pi / 2)
        lf.scale = (1, 0.25, 1)
        lf.data.materials.append(mat('palmleaf', srgb('#4f9d3a'), rough=0.8))
        flat(lf)

def rock(x, y, s):
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=1, radius=0.18 * s, location=(x, y, 0.1))
    r = bpy.context.object
    r.scale = (1.2, 1, 0.7)
    r.data.materials.append(mat('rock', srgb('#9aa0a6'), rough=0.85))
    flat(r)

def flowers(n, rad):
    cols = [srgb('#ff6f91'), srgb('#ffd166'), srgb('#ffffff'), srgb('#c17bff')]
    for i in range(n):
        a = random.uniform(0, math.tau)
        d = random.uniform(0.3, rad)
        bpy.ops.mesh.primitive_uv_sphere_add(segments=8, ring_count=4, radius=0.045, location=(math.cos(a) * d, math.sin(a) * d * 0.86, 0.5 * size + 0.02 - (d / rad) ** 2 * 0.25))
        bpy.context.object.data.materials.append(mat('flower', cols[i % 4], rough=0.6))

def house(x, y):
    z = 0.48 * size
    bpy.ops.mesh.primitive_cube_add(size=1, location=(x, y, z + 0.18))
    h = bpy.context.object
    h.scale = (0.46, 0.38, 0.38)
    h.data.materials.append(mat('wall', srgb('#f6efe2'), rough=0.85))
    bpy.ops.mesh.primitive_cone_add(vertices=4, radius1=0.36, depth=0.3, location=(x, y, z + 0.5))
    rf = bpy.context.object
    rf.rotation_euler = (0, 0, math.radians(45))
    rf.scale = (1.0, 0.85, 1)
    rf.data.materials.append(mat('roof', srgb('#e05a47'), rough=0.7))
    flat(rf)
    bpy.ops.mesh.primitive_cube_add(size=1, location=(x - 0.06, y - 0.172, z + 0.13))
    dr = bpy.context.object
    dr.scale = (0.1, 0.01, 0.18)
    dr.data.materials.append(mat('door', srgb('#6b4428'), rough=0.8))
    bpy.ops.mesh.primitive_cube_add(size=1, location=(x + 0.12, y - 0.172, z + 0.22))
    wn = bpy.context.object
    wn.scale = (0.1, 0.01, 0.09)
    wn.data.materials.append(mat('window', srgb('#ffd27a'), rough=0.3, emit=srgb('#ffbe5c'), strength=3.0))

def lighthouse(x, y):
    z = 0.4 * size
    for i in range(4):
        bpy.ops.mesh.primitive_cylinder_add(vertices=16, radius=0.13 - i * 0.012, depth=0.18, location=(x, y, z + 0.09 + i * 0.18))
        c = bpy.context.object
        c.data.materials.append(mat('lh', srgb('#f4f1ea') if i % 2 == 0 else srgb('#e05a47'), rough=0.6))
        smooth(c)
    bpy.ops.mesh.primitive_cylinder_add(vertices=16, radius=0.08, depth=0.1, location=(x, y, z + 0.8))
    bpy.context.object.data.materials.append(mat('lamp', srgb('#fff2b0'), rough=0.2, emit=srgb('#ffe28a'), strength=6))
    bpy.ops.mesh.primitive_cone_add(vertices=16, radius1=0.11, depth=0.12, location=(x, y, z + 0.91))
    bpy.context.object.data.materials.append(mat('lhroof', srgb('#3a3f4a'), rough=0.6))

def boat(x, y):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=16, ring_count=8, radius=0.3, location=(x, y, 0.02))
    hb = bpy.context.object
    hb.scale = (1, 0.38, 0.28)
    hb.data.materials.append(mat('boat', srgb('#e05a47'), rough=0.6))
    smooth(hb)
    bpy.ops.mesh.primitive_cylinder_add(vertices=6, radius=0.012, depth=0.5, location=(x, y, 0.28))
    bpy.context.object.data.materials.append(mat('mast', srgb('#6b4428')))
    bpy.ops.mesh.primitive_cone_add(vertices=3, radius1=0.16, depth=0.36, location=(x + 0.08, y, 0.3))
    sl = bpy.context.object
    sl.scale = (1, 0.08, 1)
    sl.data.materials.append(mat('sail', srgb('#fbf7ee'), rough=0.7))

def bush(x, y, s, col):
    z = 0.5 * size - ((x * x + (y / 0.86) ** 2) ** 0.5 / (1.85 * size)) ** 2 * 0.32
    for k in range(3):
        bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, radius=(0.16 - k * 0.03) * s, location=(x + (k - 1) * 0.1 * s, y + random.uniform(-0.05, 0.05), z + 0.05 + k * 0.02))
        b3 = bpy.context.object
        b3.scale = (1, 1, 0.8)
        b3.data.materials.append(mat('bush', tuple(c * (0.85 + 0.15 * k) for c in col), rough=0.85))
        flat(b3)

def pier(x, y, ang):
    for i in range(6):
        px = x + math.cos(ang) * i * 0.22
        py = y + math.sin(ang) * i * 0.22
        bpy.ops.mesh.primitive_cube_add(size=1, location=(px, py, 0.12))
        pl = bpy.context.object
        pl.scale = (0.2, 0.36, 0.035)
        pl.rotation_euler = (0, 0, ang)
        pl.data.materials.append(mat('plank', srgb('#b07a4a') if i % 2 else srgb('#9c6a3e'), rough=0.85))
        if i % 2 == 0:
            for side in (-1, 1):
                bpy.ops.mesh.primitive_cylinder_add(vertices=8, radius=0.03, depth=0.5, location=(px - math.sin(ang) * 0.16 * side, py + math.cos(ang) * 0.16 * side, -0.05))
                bpy.context.object.data.materials.append(mat('post', srgb('#6b4428'), rough=0.9))

# what grows at each stage
bpy.ops.mesh.primitive_cone_add(vertices=6, radius1=0.05, depth=0.18, location=(0.1, 0.0, 0.42 * size))
bpy.context.object.data.materials.append(mat('sprout', srgb('#62b34a')))
if STAGE >= 1:
    tree(-0.7 * size, 0.35 * size, 0.8, srgb('#5aa64a'))
    for i in range(6 + STAGE * 4):
        a = random.uniform(0, math.tau)
        d = 1.55 * size * random.uniform(0.82, 0.98)
        bush(math.cos(a) * d, math.sin(a) * d * 0.86, random.uniform(0.7, 1.2), srgb(random.choice(['#3f9a3a', '#5cb84a', '#2f8a3a'])))
    rock(1.9 * size, -0.6 * size, 1.2)
if STAGE >= 2:
    palm(0.9 * size, 0.3 * size, 1.0)
    tree(-0.2 * size, 0.7 * size, 1.0, srgb('#4f9d3a'))
    flowers(18, 1.4 * size)
if STAGE >= 3:
    house(-0.35 * size, -0.25 * size)
    tree(-1.2 * size, -0.1 * size, 0.9, srgb('#6db552'))
    palm(1.4 * size, -0.35 * size, 0.85, lean=-0.3)
if STAGE >= 4:
    lighthouse(1.15 * size, 0.75 * size)
    pier(-1.5 * size, -1.45 * size, math.radians(-118))
    boat(-2.55, -3.05)
    for (rx, ry, rs) in ((3.4, 0.4, 1.0), (3.1, -0.4, 0.7), (-3.5, 1.4, 0.9)):
        rock(rx, ry, rs)
    rock(-2.1 * size, 0.6 * size, 1.4)

# ---- camera: a 3/4 view from above, a long lens, the island a little left of centre for a 2:1 widget
cam_d = bpy.data.cameras.new('cam')
cam_d.lens = 50
cam_d.sensor_width = 36
cam = bpy.data.objects.new('cam', cam_d)
scene.collection.objects.link(cam)
cam.location = (0.0, -15.5, 10.5)
cam.rotation_euler = (Vector((0.0, 0.3, 0.0)) - cam.location).to_track_quat('-Z', 'Y').to_euler()
scene.camera = cam
cam_d.dof.use_dof = True
cam_d.dof.focus_distance = 18.6
cam_d.dof.aperture_fstop = 5.6

for i in range(FRAMES):
    oc.time = 1.0 + i * 0.12
    scene.render.filepath = os.path.join(OUT, f'stage{STAGE}_{i:03d}.png')
    bpy.ops.render.render(write_still=True)
    print('frame', STAGE, i, flush=True)
