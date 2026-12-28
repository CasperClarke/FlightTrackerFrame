"""Draws boot/bootanimation.zip, a small earth with a 3D airliner circling it, shown while the frame starts,
and boot/logo.bmp, the same earth without the airliner, for the moment before that.

Usage: python tools/make_boot.py   (needs numpy and Pillow)
"""
import io
import math
import pathlib
import struct
import zipfile

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
W, H, FPS, FRAMES, S = 720, 440, 14, 36, 3  # Kept small: Android holds every frame of a loop in memory.
CX, CY, R = W * S // 2, 165 * S, 112 * S

SUN = np.array([-0.75, 0.3, 0.55]) / np.linalg.norm([-0.75, 0.3, 0.55])


def smooth(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def whole(name):
    """The world picture from the app's own pieces."""
    parts = [[Image.open(ROOT / "assets" / f"{name}_{r}_{c}.jpg").convert("RGB") for c in range(16)] for r in range(8)]
    w, h = parts[0][0].size
    out = Image.new("RGB", (w * 16, h * 8))
    for r, row in enumerate(parts):
        for c, im in enumerate(row):
            out.paste(im, (c * w, r * h))
    return np.asarray(out.resize((2400, 1200), Image.LANCZOS), float)


def globe():
    day, night = whole("world"), whole("night")
    yy, xx = np.mgrid[0:H * S, 0:W * S]
    x, y = (xx - CX) / R, (CY - yy) / R
    d = np.sqrt(x * x + y * y)
    z = np.sqrt(np.maximum(0, 1 - x * x - y * y))
    lat0, lon0 = math.radians(28), math.radians(-85)
    lat = np.arcsin(np.clip(y * math.cos(lat0) + z * math.sin(lat0), -1, 1))
    lon = lon0 + np.arctan2(x, z * math.cos(lat0) - y * math.sin(lat0))
    h, w = day.shape[:2]
    u, v = ((lon / (2 * math.pi) + 0.5) % 1 * w).astype(int) % w, np.clip(((0.5 - lat / math.pi) * h).astype(int), 0, h - 1)
    sun = x * SUN[0] + y * SUN[1] + z * SUN[2]
    lit = smooth(sun, -0.12, 0.28)[..., None]
    ground, lights = day[v, u], night[v, u]
    water = smooth(ground[..., 2] - ground[..., 0], 12, 40)[..., None]
    half = (SUN + np.array([0, 0, 1])) / np.linalg.norm(SUN + np.array([0, 0, 1]))
    facing = np.maximum(0, x * half[0] + y * half[1] + z * half[2])
    ball = ground * (0.3 + 1.45 * np.maximum(0, sun)[..., None]) * lit
    ball += water * lit * (facing[..., None] ** 60 * 95 + facing[..., None] ** 9 * 26) * np.array([0.85, 0.95, 1.0])  # Sun on the sea.
    ball += lights * 1.15 * (1 - lit)
    air = ((1 - z) ** 2.6)[..., None] * (0.12 + 0.88 * smooth(sun, -0.35, 0.5))[..., None]  # Thicker air towards the edge.
    ball = ball * (1 - 0.65 * air) + np.array([96, 168, 255.0]) * air
    edge = np.clip((1 - d) * R / 1.5, 0, 1)[..., None]
    side = (x * SUN[0] + y * SUN[1]) / np.maximum(d, 1e-6) / math.hypot(SUN[0], SUN[1])
    strength = (0.16 + 0.84 * smooth(side, -0.7, 0.9))[..., None]
    past = np.maximum(0, d - 1)[..., None]
    glow = strength * (np.exp(-past / 0.022) * 0.75 + np.exp(-past / 0.11) * 0.32) * np.array([86, 160, 255.0])
    space = np.zeros((H * S, W * S, 3))
    rng = np.random.default_rng(4)
    stars = Image.new("L", (W * S, H * S))
    for _ in range(90):
        sx, sy, r = rng.uniform(0, W * S), rng.uniform(0, H * S), rng.uniform(0.3, 0.75) * S
        if not (abs(sy - 372 * S) < 34 * S and abs(sx - CX) < 150 * S):
            ImageDraw.Draw(stars).ellipse((sx - r, sy - r, sx + r, sy + r), fill=int(rng.uniform(40, 170)))
    space += np.asarray(stars, float)[..., None] * np.array([0.85, 0.92, 1.0]) * smooth(d, 1.05, 1.3)[..., None]
    return np.clip((space + glow) * (1 - edge) + ball * edge, 0, 255), edge[..., 0]


TILT, ROLL = math.radians(27), math.radians(-14)
FLAT = np.array([[1, 0, 0], [0, math.cos(TILT), -math.sin(TILT)], [0, math.sin(TILT), math.cos(TILT)]])
PATH = np.array([[math.cos(ROLL), -math.sin(ROLL), 0], [math.sin(ROLL), math.cos(ROLL), 0], [0, 0, 1]]) @ FLAT  # x right, y up, z to the viewer.


def at(a):
    """A place on the tilted ring around the earth, in earth radii."""
    return PATH @ np.array([math.cos(a), 0, math.sin(a)]) * 1.42


def screen(p):
    k = 1 + 0.2 * p[2]  # A little perspective.
    return CX + p[0] * R * k, CY - p[1] * R * k, k


WHITE, BLUE, GREY, GLASS = (244, 247, 252), (46, 120, 235), (150, 163, 184), (24, 34, 54)


def airliner():
    """Triangles (corners, normals, color). x to the nose, y to the left wing, z up. About 40 long."""
    out = []

    def quad(p, n, color):
        for k in ((0, 1, 2), (0, 2, 3)):
            out.append((np.array([p[i] for i in k], float), np.array([n[i] for i in k], float), color))

    def tube(rings, y0, z0, color, around=20):
        for (xa, ra, za), (xb, rb, zb) in zip(rings, rings[1:]):
            slope = (ra - rb) / (xb - xa) if xb != xa else 0
            for i in range(around):
                p, n = [], []
                for x, r, z, t in ((xa, ra, za, i), (xb, rb, zb, i), (xb, rb, zb, i + 1), (xa, ra, za, i + 1)):
                    c, d = math.cos(2 * math.pi * t / around), math.sin(2 * math.pi * t / around)
                    p.append((x, y0 + r * c, z0 + z + r * d))
                    n.append((slope, c, d))
                up = math.sin(2 * math.pi * (i + 0.5) / around)
                x = (xa + xb) / 2
                quad(p, n, color(x, up) if callable(color) else color)

    def fin(root, tip, thick, color):
        """A wing: front and back edge at the root and at the tip, as a flat diamond in section."""
        (f0, b0), (f1, b1) = (np.array(root, float), np.array(tip, float))
        flat = np.cross(b0 - f0, f1 - f0)
        flat /= np.linalg.norm(flat)
        m0, m1 = f0 * 0.65 + b0 * 0.35, f1 * 0.65 + b1 * 0.35
        for side in (1, -1):
            t0, t1 = m0 + flat * thick * side, m1 + flat * thick * 0.35 * side
            for p in ((f0, t0, t1, f1), (t0, b0, b1, t1)):
                n = np.cross(p[1] - p[0], p[3] - p[0])
                quad(p, [n * (1 if n @ flat * side > 0 else -1)] * 4, color)

    def paint(x, up):
        if 15.8 < x < 17.6 and up > 0.35:
            return GLASS
        if x < -13:
            return BLUE
        return GLASS if 0.05 < up < 0.2 and x < 14.5 and int(x * 2) % 2 else GREY if up < -0.6 else WHITE

    body = [(20, 0.05, -0.5), (19.5, 0.75, -0.4), (18.5, 1.3, -0.25), (17.5, 1.75, -0.1), (15.8, 2.1, 0), (14.5, 2.2, 0)] + [(x / 2, 2.25, 0) for x in range(28, -9, -1)] + [
            (-8, 2.2, 0.05), (-13, 1.7, 0.45), (-17, 0.95, 1.0), (-20, 0.25, 1.4)]
    tube(body, 0, 0, paint, 24)
    for s in (1, -1):
        fin([(6, s * 1.5, -1), (-3.5, s * 1.5, -1)], [(-5.5, s * 17.5, 1), (-8, s * 17.5, 1)], 0.55, (222, 229, 240))
        fin([(-5.5, s * 17.4, 1), (-8, s * 17.4, 1)], [(-8, s * 18.4, 3.4), (-9.3, s * 18.4, 3.4)], 0.15, BLUE)
        fin([(-13.5, s * 0.8, 0.9), (-17.5, s * 0.8, 0.9)], [(-17.6, s * 7, 1.6), (-19.5, s * 7, 1.6)], 0.25, (222, 229, 240))
        tube([(6.6, 0.2, 0), (6.5, 1.1, 0)], s * 6, -2.3, GLASS, 14)
        tube([(6.5, 1.25, 0), (5.5, 1.45, 0), (3, 1.35, 0), (0.8, 0.8, 0)], s * 6, -2.3, BLUE, 14)
    fin([(-11.5, 0, 1.7), (-17.8, 0, 1.6)], [(-17.8, 0, 8.6), (-20.6, 0, 8.6)], 0.3, BLUE)
    return out


def draw_plane(mesh, a, color, cover):
    """The airliner at that point of its round, with its own depth, light and shine."""
    p, ahead = at(a), at(a - 0.02) - at(a)
    nose = ahead / np.linalg.norm(ahead)
    out, axis = p / np.linalg.norm(p), PATH @ np.array([0, 1.0, 0])
    lean = math.radians(-9 + 3 * math.sin(a))  # Level, but for a slight lean into the turn.
    up = axis * math.cos(lean) + out * math.sin(lean)
    left = np.cross(up, nose)
    turn = np.stack([nose, left, up])
    x0, y0, k = screen(p)
    size = 2.45 * S * k
    # Its shadow: every corner carried on along the sunlight until it meets the ground.
    shade = Image.new("L", (cover.shape[1], cover.shape[0]))
    for corners, _, _ in mesh:
        q = p + corners @ turn * 2.45 / 112
        along = q @ SUN
        room = along ** 2 - (q * q).sum(axis=1) + 1
        if (room <= 0).any() or (along <= 0).any():
            continue
        g = q - (along - np.sqrt(room))[:, None] * SUN
        if (g[:, 2] > 0.02).all():
            ImageDraw.Draw(shade).polygon([(CX + c[0] * R, CY - c[1] * R) for c in g], fill=255)
    shade = np.asarray(shade.filter(ImageFilter.GaussianBlur(1.6 * S)), float) / 255
    depth = np.full(cover.shape, -1e9)
    half = (SUN + np.array([0, 0, 1])) / np.linalg.norm(SUN + np.array([0, 0, 1]))
    for corners, normals, paint in mesh:
        v, n = corners @ turn * size, normals @ turn
        n = n / np.maximum(1e-9, np.linalg.norm(n, axis=1))[:, None]
        px, py = x0 + v[:, 0], y0 - v[:, 1]
        area = (px[1] - px[0]) * (py[2] - py[0]) - (px[2] - px[0]) * (py[1] - py[0])
        if abs(area) < 1e-6:
            continue
        l, r, t, b = int(px.min()), int(px.max()) + 2, int(py.min()), int(py.max()) + 2
        yy, xx = np.mgrid[t:b, l:r]
        w1 = ((xx - px[0]) * (py[2] - py[0]) - (px[2] - px[0]) * (yy - py[0])) / area
        w2 = ((px[1] - px[0]) * (yy - py[0]) - (xx - px[0]) * (py[1] - py[0])) / area
        w0 = 1 - w1 - w2
        z = w0 * v[0, 2] + w1 * v[1, 2] + w2 * v[2, 2]
        hit = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6) & (z > depth[t:b, l:r])
        if not hit.any():
            continue
        m = w0[..., None] * n[0] + w1[..., None] * n[1] + w2[..., None] * n[2]
        m = m / np.maximum(1e-9, np.linalg.norm(m, axis=2))[..., None]
        m = np.where(m[..., 2:] < 0, -m, m)
        # Sunlight, dark sky above, blue light from the earth on the side that faces it, and a thin bright edge.
        light = (0.3 + 0.1 * (m @ up) + 0.85 * np.maximum(0, m @ SUN))[..., None] + np.maximum(0, m @ -out)[..., None] * np.array([0.05, 0.13, 0.26])
        light = light + ((1 - m[..., 2:]) ** 3) * np.array([0.12, 0.2, 0.32])
        shine = 150 * np.maximum(0, m @ half) ** 30
        lit = np.clip(np.array(paint) * light + shine[..., None], 0, 255)
        color[t:b, l:r][hit] = lit[hit]
        depth[t:b, l:r][hit] = z[hit]
        cover[t:b, l:r][hit] = 1
    return shade


def logo(im):
    """The same kind of file as the maker's, to the byte: upright 800 x 1280, 256 colors, not compressed."""
    small = im.rotate(-90, expand=True).quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG)
    colors = (small.getpalette() + [0] * 768)[:768]
    head = b"BM" + struct.pack("<IHHI", 1078 + 800 * 1280, 0, 0, 1078) + struct.pack("<IiiHHIIiiII", 40, 800, 1280, 1, 8, 0, 800 * 1280, 11811, 11811, 256, 256)
    table = b"".join(bytes((colors[i + 2], colors[i + 1], colors[i], 0)) for i in range(0, 768, 3))
    rows = np.asarray(small)[::-1]
    (ROOT / "boot" / "logo.bmp").write_bytes(head + table + rows.tobytes())


def main():
    ball, inside = globe()
    font = ImageFont.truetype(str(ROOT / "assets" / "Figtree-Light.ttf"), 44 * S)
    out = zipfile.ZipFile(ROOT / "boot" / "bootanimation.zip", "w", zipfile.ZIP_STORED)  # Android can't read a compressed one.
    out.writestr("desc.txt", f"{W} {H} {FPS}\np 0 0 part0 #000000\n")
    small = []
    still = Image.fromarray(ball.astype("uint8"))
    ImageDraw.Draw(still).text((W * S / 2, 372 * S), "Flight Frame", font=font, fill=(255, 255, 255), anchor="mm")
    screen_size = Image.new("RGB", (1280, 800))
    screen_size.paste(still.resize((W, H), Image.LANCZOS), ((1280 - W) // 2, (800 - H) // 2))  # Where Android will put the animation.
    logo(screen_size)
    mesh = airliner()
    for f in range(FRAMES):
        a = -2 * math.pi * f / FRAMES
        pic = ball.copy()
        color, cover = np.zeros_like(pic), np.zeros(inside.shape)
        shade = draw_plane(mesh, a, color, cover)
        pic *= (1 - 0.6 * shade * inside)[..., None]
        far, close = Image.new("L", (W * S, H * S)), Image.new("L", (W * S, H * S))
        for i in range(90, 5, -1):  # The trail, fading and spreading out behind.
            p, q = at(a + i * 0.02), at(a + i * 0.02 - 0.022)
            (x0, y0, k), (x1, y1, _) = screen(p), screen(q)
            ImageDraw.Draw(close if p[2] > 0 else far).line((x0, y0, x1, y1), fill=int(215 * (1 - i / 90) ** 1.4), width=max(1, round((1.3 + i / 45) * S * k)))
        for layer, hidden in ((far, True), (close, False)):
            soft = np.maximum(np.asarray(layer.filter(ImageFilter.GaussianBlur(0.6 * S)), float), 0.5 * np.asarray(layer.filter(ImageFilter.GaussianBlur(3 * S)), float))
            alpha = soft / 255 * 0.8 * (1 - inside if hidden else 1)
            pic = pic * (1 - alpha[..., None]) + np.array([190, 226, 255.0]) * alpha[..., None]
        if at(a)[2] < 0:
            cover = cover * (1 - inside)
        pic = pic * (1 - cover[..., None]) + color * cover[..., None]
        im = Image.fromarray(pic.astype("uint8"))
        ImageDraw.Draw(im).text((W * S / 2, 372 * S), "Flight Frame", font=font, fill=(255, 255, 255), anchor="mm")
        im = im.resize((W, H), Image.LANCZOS)
        png = io.BytesIO()
        im.save(png, "PNG", optimize=True)
        out.writestr(f"part0/{f:03d}.png", png.getvalue())
        small.append(im)
    out.close()
    small[0].save(ROOT / "boot" / "preview.gif", save_all=True, append_images=small[1:], duration=round(1000 / FPS), loop=0)
    sheet = Image.new("RGB", (W * 2, H * 2))
    for i in range(4):
        sheet.paste(small[(i * FRAMES // 4 + 4) % FRAMES], (i % 2 * W, i // 2 * H))
    return sheet


if __name__ == "__main__":
    import sys
    sheet = main()
    if len(sys.argv) > 1:
        sheet.save(sys.argv[1])
