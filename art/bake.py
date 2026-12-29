"""Builds assets/skull.bin, the 3D model the app draws live. Needs: pip install bpy numpy

Usage: python3 bake.py STL_DIR OUT_FILE

For every vertex it traces rays to find which directions are open sky, and stores the answer
as 9 spherical harmonics numbers. The app uses them for soft shadows that react to head turns.

File (little endian): int32 vertices, headIndices, jawIndices; then per vertex 24 bytes:
int16 x,y,z,0 (units of 2/32767) | int8 nx,ny,nz,material | int8 sh[9],0,0,0 (units of 4/127);
then uint32 indices. Material: 0 bone, 127 tooth, -127 black core. y is up, z faces the viewer.
The jaw's vertices are stored relative to its hinge.
"""
import glob, math, os, sys
from multiprocessing import get_context
import bpy
import numpy as np
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree

LOWER = {52748, 55686, 55687, 55692, 55693, 55694, 55695, 55703, 55704, 55705, 55706,
         57140, 57141, 57142, 57143}
CENTER, HINGE = Vector((0, -92, 1534)), Vector((0, -103, 1512))
JAW_BAKE = Matrix.Translation(HINGE) @ Matrix.Rotation(math.radians(4), 4, "X") @ Matrix.Translation(-HINGE)
RAYS = 128


def load(stl):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    parts = []
    for f in sorted(glob.glob(os.path.join(stl, "FMA*.stl"))):
        fid = int(os.path.basename(f)[3:-4])
        bpy.ops.wm.stl_import(filepath=f)
        parts.append((bpy.context.object, fid in LOWER, 127 if fid >= 55600 else 0))
    bpy.ops.mesh.primitive_uv_sphere_add(radius=1, location=(0, -112, 1505), segments=24, ring_count=12)
    o = bpy.context.object
    o.scale = (22, 22, 17)
    bpy.ops.object.transform_apply()
    parts.append((o, False, -127))
    return parts


def arrays(o):
    me = o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
    me.calc_loop_triangles()
    v = np.empty(len(me.vertices) * 3, "f"); me.vertices.foreach_get("co", v)
    n = np.empty(len(me.vertices) * 3, "f"); me.vertex_normals.foreach_get("vector", n)
    t = np.empty(len(me.loop_triangles) * 3, "i"); me.loop_triangles.foreach_get("vertices", t)
    return v.reshape(-1, 3), n.reshape(-1, 3), t.reshape(-1, 3)


def sh(d):
    x, y, z = d[:, 0], d[:, 1], d[:, 2]
    return np.stack([0 * x + .282095, .488603 * y, .488603 * z, .488603 * x, 1.092548 * x * y,
                     1.092548 * y * z, .315392 * (3 * z * z - 1), 1.092548 * x * z,
                     .546274 * (x * x - y * y)], 1)


def trace(job):
    lo, hi = job
    k = np.arange(RAYS) + .5
    phi, cz = k * math.pi * (1 + 5 ** .5), 1 - 2 * k / RAYS
    dirs = np.stack([np.cos(phi) * np.sqrt(1 - cz * cz), np.sin(phi) * np.sqrt(1 - cz * cz), cz], 1)
    basis = sh(dirs)
    out, cast = np.zeros((hi - lo, 9)), TREE.ray_cast
    for i in range(lo, hi):
        n = N[i]
        up = dirs @ n
        # Directions below the surface copy their mirror image, so open areas come out evenly lit.
        d = dirs - np.where(up < 0, 2 * up, 0)[:, None] * n
        org = (V[i] + n * .4).tolist()
        vis = np.array([cast(org, q, 300)[0] is None for q in d.tolist()])
        out[i - lo] = vis @ basis * (4 * math.pi / RAYS)
    return out


def trace_all(verts, normals, tris):
    global V, N, TREE
    V, N, TREE = verts, normals, BVHTree.FromPolygons(verts.tolist(), tris.tolist())
    edges = np.linspace(0, len(V), 33).astype(int)
    with get_context("fork").Pool(4) as p:
        return np.concatenate(p.map(trace, zip(edges[:-1], edges[1:]), chunksize=1))


def main():
    stl, out = sys.argv[1:3]
    parts = load(stl)
    for o, low, mat in parts:
        if mat == -127: continue
        s = o.modifiers.new("s", "SMOOTH"); s.factor, s.iterations = .5, 5
        d = o.modifiers.new("d", "DECIMATE"); d.ratio = .3 if mat else .34
    vs, ns, ts, jaws, mats, base = [], [], [], [], [], 0
    for o, low, mat in parts:
        v, n, t = arrays(o)
        vs.append(v); ns.append(n); ts.append(t + base); base += len(v)
        jaws.append(np.full(len(v), low)); mats.append(np.full(len(v), mat))
    v, n, t = map(np.concatenate, (vs, ns, ts))
    jaw, mat = np.concatenate(jaws), np.concatenate(mats)
    posed = v.copy()
    m = np.array(JAW_BAKE)
    posed[jaw] = v[jaw] @ m[:3, :3].T + m[:3, 3]
    coef = trace_all(posed, n, t)

    # Drop surfaces nothing outside can see, such as the inside of the braincase.
    seen = coef[:, 0] > 1e-6
    t = t[seen[t].any(1)]
    used = np.zeros(len(v), bool); used[t] = True
    remap = np.cumsum(used) - 1
    v, n, jaw, mat, coef, t = v[used], n[used], jaw[used], mat[used], coef[used], remap[t]

    v = v - np.where(jaw[:, None], np.array(HINGE), np.array(CENTER))
    flip = lambda a: np.stack([a[:, 0], a[:, 2], -a[:, 1]], 1)
    # Same axis change for the baked directions: evaluate, then refit in the new axes.
    k = np.arange(400) + .5
    phi, cz = k * math.pi * (1 + 5 ** .5), 1 - 2 * k / 400
    d = np.stack([np.cos(phi) * np.sqrt(1 - cz * cz), np.sin(phi) * np.sqrt(1 - cz * cz), cz], 1)
    coef = coef @ (sh(d).T @ sh(flip(d))) * (4 * math.pi / 400)

    vert = np.zeros(len(v), [("p", "<i2", 4), ("n", "i1", 4), ("s", "i1", 12)])
    vert["p"][:, :3] = np.round(flip(v) / 100 / 2 * 32767)
    vert["n"][:, :3] = np.round(flip(n) * 127); vert["n"][:, 3] = mat
    vert["s"][:, :9] = np.clip(np.round(coef / 4 * 127), -127, 127)
    tj = jaw[t[:, 0]]
    head, low = t[~tj], t[tj]
    with open(out, "wb") as f:
        f.write(np.array([len(v), head.size, low.size], "<i4").tobytes())
        f.write(vert.tobytes()); f.write(np.concatenate([head, low]).astype("<u4").tobytes())
    print("DONE vertices", len(v), "triangles", len(t), "bytes", os.path.getsize(out))


main()
