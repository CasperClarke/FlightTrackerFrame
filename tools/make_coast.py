"""Builds assets/coast.bin: where ships can go, for the way a cruise ship is thought to take. Needed again only when a coast has changed.

    pip install numpy scipy shapely rasterio pyarrow
    python3 tools/make_coast.py FOLDER      # about 10 minutes and 7 GB in that folder, the land of the whole world from Overture Maps (OpenStreetMap, ODbL: assets/coast-LICENSE.txt)

The world from 80 degrees north to 65 south in squares of a quarter of a degree, from the northwest, row by row:
  1 byte each: 0 all water, 1 all land, 2 both.
  2 bytes each: how one gets to the square to the east, southwest, south and southeast, 2 bits each from the lowest: 0 over open water,
    1 only through a narrow place, 2 not at all; then in the upper byte where its water is, as row * 16 + column of its 16 x 16 parts.
  64 bytes for each square that has both, 2 bits for each part, the first in the highest bits: 0 open, 1 land is near, 2 some land in it, 3 land.
Everything is laid out one after the other, first all of the first kind. Canals are in Lanes.java's lines, not here.
"""
import os, pickle, sys
import numpy as np, shapely
from multiprocessing import Pool
from scipy import ndimage

S, WIDE, TALL = 256, 1440, 580
RIVERS = [(-73.7, 45.4, -70.3, 47.3), (-49.2, -1.7, -47.9, -0.2)]  # Where the coastline ends too far out for ships: west, south, east, north. To Montreal, to Belem.
SHUT = [(45.70, 45.60, -61.50, -61.35), (55.1, 54.75, -163.45, -163.25)]  # Too narrow for them: north, south, west, east. Canso Canal, False Pass.
at = lambda n: os.path.join(sys.argv[1], n)

def land():
    if os.path.exists(at('land.pkl')): return
    import pyarrow.compute as pc, pyarrow.dataset as ds, pyarrow.fs as fs
    s3 = fs.S3FileSystem(anonymous=True, region='us-west-2')
    d = ds.dataset('overturemaps-us-west-2/release/2026-12-16.0/theme=base/type=land/', filesystem=s3, format='parquet')
    out = []
    for b in d.scanner(columns=['geometry'], filter=(pc.field('subtype') == 'land') & (pc.field('class') == 'land')).to_batches():
        if b.num_rows: out += shapely.to_wkb(shapely.simplify(shapely.from_wkb(np.array(b.column('geometry').to_pylist(), dtype=object)), 0.0002)).tolist()
    pickle.dump(out, open(at('land.pkl'), 'wb'))

def rivers():
    if os.path.exists(at('rivers.pkl')): return
    import pyarrow.compute as pc, pyarrow.dataset as ds, pyarrow.fs as fs
    d = ds.dataset('overturemaps-us-west-2/release/2026-12-16.0/theme=base/type=water/', filesystem=fs.S3FileSystem(anonymous=True, region='us-west-2'), format='parquet')
    out = []
    for w, s, e, n in RIVERS:
        f = lambda k: pc.field('bbox', k)
        t = d.to_table(columns=['geometry'], filter=(f('xmin') < e) & (f('xmax') > w) & (f('ymin') < n) & (f('ymax') > s) & pc.field('class').isin(['river', 'water', 'lake', 'bay', 'canal']))
        out += [g for g in t.column('geometry').to_pylist() if (x := shapely.from_wkb(g)).geom_type.endswith('Polygon') and x.area > .0005]
    pickle.dump(out, open(at('rivers.pkl'), 'wb'))

def picture(name, touched):
    """1 where there is land, 256 to a degree: at the middle of the dot, or anywhere in it."""
    global block
    if os.path.exists(at(name)): return
    from rasterio.features import rasterize
    from rasterio.transform import from_origin
    g = shapely.from_wkb(np.array(pickle.load(open(at('land.pkl'), 'rb')), dtype=object)); tree = shapely.STRtree(g)
    m = np.memmap(at(name), dtype=np.uint8, mode='w+', shape=(145 * S, 360 * S))
    def block(a):
        r, c = a; lat, lon = 80 - r, c - 180
        s = [x for x in g[tree.query(shapely.box(lon - .01, lat - 5.01, lon + 5.01, lat + .01))] if not x.is_empty]
        if s: m[r * S:(r + 5) * S, c * S:(c + 5) * S] = rasterize([(x, 1) for x in s], out_shape=(5 * S, 5 * S), transform=from_origin(lon, lat, 1 / S, 1 / S), dtype=np.uint8, all_touched=touched)
    with Pool(4) as p: list(p.imap_unordered(block, [(r, c) for r in range(0, 145, 5) for c in range(0, 360, 5)], chunksize=8))
    water = [shapely.from_wkb(g) for g in pickle.load(open(at('rivers.pkl'), 'rb'))]
    for w, s, e, n in RIVERS:
        a, b, c, d = int((80 - n) * S), int((80 - s) * S), int((w + 180) * S), int((e + 180) * S)
        wet = rasterize([(x, 1) for x in water], out_shape=(b - a, d - c), transform=from_origin(c / S - 180, 80 - a / S, 1 / S, 1 / S), dtype=np.uint8)
        if touched: wet = 1 - ndimage.binary_dilation(1 - wet, np.ones((3, 3)))
        m[a:b, c:d] &= 1 - wet.astype(np.uint8)
    m.flush()

def states():
    """The parts, 64 to a degree."""
    mid, any_ = (np.memmap(at(n), dtype=np.uint8, mode='r', shape=(145 * S, 360 * S)) for n in ('land256.u8', 'touch256.u8'))
    out = np.zeros((TALL * 16, WIDE * 16), np.uint8)
    for r in range(TALL):
        f = lambda m: np.asarray(m[r * 64:(r + 1) * 64]).reshape(16, 4, WIDE * 16, 4).mean((1, 3))
        a, b = f(mid), f(any_)
        out[r * 16:(r + 1) * 16] = np.where(a > .5, 3, np.where(b > 0, 2, 0))
    near = ndimage.binary_dilation(np.pad(out >= 2, ((0, 0), (2, 2)), 'wrap'), np.ones((3, 3)), 2)[:, 2:-2]
    out[near & (out == 0)] = 1
    for n, s_, w, e in SHUT: out[int((80 - n) * 64):int((80 - s_) * 64), int((w + 180) * 64):int((e + 180) * 64)] = 3
    return out

def main():
    land(); rivers(); picture('land256.u8', False); picture('touch256.u8', True)
    s = states(); np.save(at('states.npy'), s)
    b = s.reshape(TALL, 16, WIDE, 16).transpose(0, 2, 1, 3)
    kind = np.where((b == 3).all((2, 3)), 1, np.where((b == 0).all((2, 3)), 0, 2)).astype(np.uint8)
    where = np.full((TALL, WIDE), 8 * 16 + 8, np.int32)
    for r, c in np.argwhere(kind == 2):  # The middle of its largest water.
        for most in (1, 2):
            l, n = ndimage.label(b[r, c] <= most, np.ones((3, 3)))
            if n: break
        if not n: continue
        big = l == 1 + np.argmax(np.bincount(l.ravel())[1:])
        d = ndimage.distance_transform_edt(np.pad(big, 1))[1:-1, 1:-1] - np.hypot(*(np.mgrid[:16, :16] - 7.5)) * .05
        where[r, c] = np.argmax(np.where(big, d, -9))
    links = np.zeros((TALL, WIDE), np.int32)
    p = np.pad(s, ((16, 16), (0, 0)), constant_values=3)
    look = ndimage.maximum_filter(kind, size=3, mode='wrap') > 0
    for r, c in np.argwhere(look):
        cols = np.arange((c - 1) * 16, (c + 2) * 16) % (WIDE * 16)
        around = p[r * 16:(r + 3) * 16][:, cols]
        l = [ndimage.label(around <= most, np.ones((3, 3)))[0] for most in (1, 2)]
        a = where[r, c]; v = 0
        for i, (dy, dx) in enumerate(((0, 1), (1, -1), (1, 0), (1, 1))):
            if r + dy >= TALL: v |= 2 << 2 * i; continue
            o = where[r + dy, (c + dx) % WIDE]
            q = [(x[16 + a // 16, 16 + a % 16], x[16 + dy * 16 + o // 16, 16 + dx * 16 + o % 16]) for x in l]
            v |= (0 if q[0][0] and q[0][0] == q[0][1] else 1 if q[1][0] and q[1][0] == q[1][1] else 2) << 2 * i
        links[r, c] = v
    m = b[kind == 2].reshape(-1, 64, 4)
    parts = (m[:, :, 0] << 6 | m[:, :, 1] << 4 | m[:, :, 2] << 2 | m[:, :, 3]).astype(np.uint8)
    out = kind.tobytes() + (links | where << 8).astype('>u2').tobytes() + parts.tobytes()
    open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'coast.bin'), 'wb').write(out)
    import zlib
    print(len(out), 'bytes,', len(zlib.compress(out, 9)), 'packed,', int((kind == 2).sum()), 'squares with both,', [int((s == i).sum()) for i in range(4)])

if __name__ == '__main__': main()
