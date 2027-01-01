"""What passes behind an aircraft on its card. Lines U of the livery file: U and a name, [by day], [what shines at night]. Tab separated.

As in landscapes.py: 1000 wide, heights go up from the ground, which is 300 down, and every picture goes on at its right edge where it begins at the left
one. Here there are 45 more below the ground. The frame paints each once, cuts off what is empty and then only slides it: PlaneScene says which, how large and how fast.
What is far away over land are the far pictures of the landscapes, lines ZL. No sky in any of them, the app paints it.
  big mid small         an airport behind the apron: large, with airline service, an airfield
  runway apron          the ground an aircraft rolls on
  fields, and _d _m _u _i  the land below one that flies: farmland, desert, mountains and woods, a city, ice
  sea deck clouds       water, a closed layer of clouds from above, single clouds
"""
import json
from landscapes import *
def puff(x, u, w, c='#ffffff'):
    return M(c, [(x - w, u), (x - w * 1.12, u + w * .3, x - w * .72, u + w * .32), (x - w * .62, u + w * .62, x - w * .22, u + w * .55), (x + w * .08, u + w * .92, x + w * .42, u + w * .5), (x + w * .8, u + w * .55, x + w * .8, u + w * .26), (x + w * 1.15, u + w * .2, x + w, u)])
def tail(x, h, c, c2):  # the tail and back of an airliner parked behind, nose away to the left
    return [P('#eef1f3', (x - h * 2.5, 20), (x - h * 2.6, 20 + h * .34, x - h * 2.2, 20 + h * .36), (x - h * .2, 20 + h * .38), (x + h * .36, 20 + h * .34), (x + h * .3, 20 + h * .22), (x - h * .4, 20)),
            R('#d4dade', x - h * 2.4, x - h * .4, 18, 20 + h * .1), P(c, (x - h * .42, 20 + h * .37), (x + h * .02, 20 + h), (x + h * .28, 20 + h), (x + h * .2, 20 + h * .36)), P(c2, (x - h * .25, 20 + h * .62), (x + h * .02, 20 + h), (x + h * .28, 20 + h), (x + h * .25, 20 + h * .74)),
            win(x - h * 2.1, x - h * .5, 20 + h * .29, h * .1, h * .045, h * .07, '#54616b')]
def tower(x, h, w=26):
    return [P('#dfe3e4', (x - w * .36, 0), (x - w * .28, h * .78), (x + w * .28, h * .78), (x + w * .36, 0)), P('#c2c9cc', (x + w * .05, 0), (x + w * .05, h * .78), (x + w * .28, h * .78), (x + w * .36, 0)),
            P('#eef0f0', (x - w * .28, h * .74), (x - w * .78, h * .82), (x + w * .78, h * .82), (x + w * .28, h * .74)), P('#4f7288', (x - w * .7, h * .82), (x - w * .86, h * .94), (x + w * .86, h * .94), (x + w * .7, h * .82)),
            S('#dfe6ea', 1.4, *[((x + w * k * .7, h * .82), (x + w * k * .86, h * .94)) for k in (-.55, -.1, .35, .75)]), P('#8b979e', (x - w * .9, h * .94), (x - w * .5, h), (x + w * .5, h), (x + w * .9, h * .94)), S('#8b979e', 1.6, ((x, h), (x, h * 1.12)))]
def bridge(x):
    return [R('#c9d0d3', x - 34, x + 34, 34, 54), R('#9aa6ac', x - 34, x + 34, 34, 39), win(x - 30, x + 30, 50, 10, 6, 6, '#6c8796'), R('#8a969c', x - 4, x + 4, 0, 34)]
def big():
    o = tower(742, 196, 32)
    # Glass hall with a roof in waves, in two halves, and the piers beside it.
    o += [R('#b9c4c9', -10, 1010, 0, 74), R('#dfe4e6', -10, 1010, 74, 80), win(0, 1000, 70, 20, 15, 22, '#6f93a8')]
    for x0, x1, h in ((60, 360, 128), (400, 690, 118)):
        w = (x1 - x0) / 3
        o += [G('#a9c6d6', '#6f93a8', h, 0, *box(x0 + 8, x1 - 8, 0, h)), S('#e6edf0', 1.6, *[((x, 0), (x, h)) for x in range(int(x0) + 8, int(x1), 18)], ((x0 + 8, h * .5), (x1 - 8, h * .5)), ((x0 + 8, h * .75), (x1 - 8, h * .75)))]
        o += [P('#f1f3f3', (x0 - 14, h - 4), *[p for i in range(3) for p in ((x0 + w * (i + .5), h + 42, x0 + w * (i + 1), h + 2),)], (x1 + 14, h - 4), (x1, h - 10), (x0, h - 10)), R('#c4ccd0', x0, x1, h - 13, h - 8)]
    o += bridge(40) + bridge(385) + bridge(840) + tail(250, 84, '#2c4f86', '#c8463e') + tail(640, 78, '#2f7d78', '#e0b84c') + tail(930, 80, '#b8433c', '#8e2f2c')
    return o
def mid():
    o = tower(300, 158, 24)
    o += [R('#d9cfbd', 380, 760, 0, 62), R('#8a5a48', 380, 760, 0, 18), win(392, 750, 50, 26, 19, 24, '#5f8296'), P('#5d6a72', (364, 62), (400, 84), (740, 84), (776, 62)), R('#e8e0d0', 520, 620, 0, 84), P('#5d6a72', (506, 84), (570, 112), (634, 84)), win(530, 612, 74, 21, 16, 56, '#7ba0b3')]
    o += [P('#b7c0c4', (40, 0), (40, 62), (105, 92, 170, 62), (170, 0)), R('#8d999f', 58, 152, 0, 52), S('#b7c0c4', 2, ((82, 0), (82, 52)), ((105, 0), (105, 52)), ((128, 0), (128, 52)))]
    o += [P('#a9b6bb', (850, 0), (850, 54), (905, 80, 960, 54), (960, 0)), R('#7f8b91', 866, 944, 0, 44)]
    o += tail(705, 62, '#2c4f86', '#d7dde2')
    return o
def small():
    o = [trees('#5b8554', (70, 26, 26), (122, 20, 20), (455, 24, 24), (880, 26, 27), (930, 20, 21))]
    def hangar(x, w, h, c, d): return [P(c, (x, 0), (x, h * .68), (x + w / 2, h), (x + w, h * .68), (x + w, 0)), R(d, x + w * .12, x + w * .88, 0, h * .58), S(c, 2, *[((x + w * k, 0), (x + w * k, h * .58)) for k in (.31, .5, .69)]), P('#6d7a81', (x - 5, h * .66), (x + w / 2, h * 1.04), (x + w + 5, h * .66), (x + w, h * .62), (x + w / 2, h * .97), (x, h * .62))]
    o += hangar(160, 130, 84, '#c7d0d3', '#93a0a6') + hangar(300, 110, 74, '#b0584a', '#8b4438') + hangar(520, 130, 80, '#d8d3c4', '#a9a594')
    o += [R('#efe9dc', 690, 770, 0, 40), P('#7a4a3c', (682, 40), (704, 62), (756, 62), (778, 40)), win(700, 764, 30, 20, 11, 13, '#55707f')]
    # Windsock, and a beacon on its frame.
    o += [S('#6d7a81', 3, ((825, 0), (825, 92))), P('#e8742c', (825, 92), (868, 82), (868, 74), (825, 76)), P('#f6f2ea', (838, 89), (850, 86), (850, 75), (838, 76)), S('#8b979e', 2.2, ((470, 0), (480, 118)), ((494, 0), (484, 118)), ((473, 36), (491, 36)), ((476, 72), (488, 72))), R('#3e4c56', 474, 490, 118, 128)]
    return o
def runway():
    return [R('#7f9a5c', 0, 1000, 8, 26), R('#8fab68', 0, 1000, 8, 15), R('#5a6167', 0, 1000, -40, 9), R('#e9ecec', 0, 1000, 4, 6.5), win(0, 1000, -17, 125, 74, 6, '#eef0f0'), R('#656c72', 0, 1000, -40, -30),
            M('#39424a', box(210, 214, 9, 18), box(246, 250, 9, 18)), R('#1f262c', 204, 256, 17, 34), R('#d8b53a', 207, 253, 19, 32), M('#1f262c', box(222, 226, 22, 29), box(232, 238, 22, 29)), M('#d8dde0', *[box(x - 3, x + 3, 8, 13) for x in range(50, 1000, 100)])]
def apron():
    return [R('#aeb4b4', 0, 1000, -40, 12), R('#bfc4c3', 0, 1000, 6, 12), S('#40707a7e', 1.4, *[((x, 12), (x - 40, -40)) for x in range(20, 1060, 125)], ((0, -14), (1000, -14))), R('#dcb63c', 0, 1000, -22, -19)]
def sea():
    return [G('#6fa9c4', '#2f6c93', 90, 0, *box(0, 1000, 0, 90)), S('#48ffffff', 1.8, *[((x, u), (x + w, u)) for x, u, w in ((40, 80, 50), (190, 64, 80), (350, 76, 40), (470, 48, 110), (640, 70, 70), (820, 58, 90), (90, 34, 130), (330, 22, 120), (600, 26, 150), (860, 18, 110))]), P('#f3f5f5', (560, 84), (563, 92), (600, 92), (606, 84)), P('#39556b', (556, 82), (552, 87), (612, 87), (606, 82))]
def fields(c=('#a8b978', '#c9bd7c', '#8fa868', '#bfc58a', '#9db272', '#d3c58c', '#86a066'), a0='#9fb58a', b0='#8ca764', river='#6f9fb8'):
    o = [G(a0, b0, 90, 0, *box(0, 1000, 0, 90))]
    rows = ((62, 84, 100), (34, 62, 125), (0, 34, 200))
    for r, (a, b, w) in enumerate(rows):
        for i in range(int(1000 / w)):
            x = i * w; k = w * .28; col = c[(i * 3 + r * 2) % 7]
            for z in ((x,) if x + k + w <= 1000 else (x, x - 1000)): o.append(P(col, (z + 2, a + 1), (z + k + 2, b - 1), (z + k + w - 2, b - 1), (z + w - 2, a + 1)))
    return o + [S('#70f0ead8', 2, ((0, 62), (1000, 62)), ((0, 34), (1000, 34))), S(river, 5, ((-5, 30), (120, 62, 250, 46), (380, 30, 510, 44), (640, 58, 760, 42), (880, 26, 1005, 30)))]
def deck():  # A sea of clouds from above.
    o = [hills('#dfe9f1', 62, (9, 4, .1), (6, 9, .4), step=20)]
    o += each(lambda x: [puff(x, 48, 70, '#e6eef4')], 60, 260, 420, 640, 840, room=100) + [hills('#f0f5f8', 46, (7, 5, .6), (4, 11, .2), step=20)] + each(lambda x: [puff(x, 22, 88, '#ffffff')], 130, 380, 560, 760, 960, room=120) + [R('#ffffff', 0, 1000, 0, 26)]
    return o
def clouds(): return [s for x, u, w in ((130, 150, 64), (430, 205, 46), (700, 120, 74), (900, 190, 40)) for s in (puff(x, u, w, '#dbe7f0'), puff(x + w * .2, u + w * .06, w * .8, '#fbfdfe'))]

# What shines at night: only these, over the darkened picture.
def big_(): return [win(0, 1000, 70, 20, 15, 22, '#e6ffd78a')] + [s for x0, x1, h in ((60, 360, 128), (400, 690, 118)) for s in (G('#d0ffdc98', '#a0ffc06a', h - 14, 0, *box(x0 + 8, x1 - 8, 0, h - 14)), S('#80605030', 1.6, *[((x, 0), (x, h - 14)) for x in range(int(x0) + 8, int(x1), 18)]))] + [P('#c0bfe8ff', (742 - 22, 161), (742 - 27, 184), (742 + 27, 184), (742 + 22, 161))] + [spots('#ff4a3c', 4, (742, 220))]
def mid_(): return [win(392, 750, 50, 26, 19, 24, '#f0ffd98e'), win(530, 612, 74, 21, 16, 56, '#f0ffe3a6'), P('#c0bfe8ff', (283, 130), (280, 148), (320, 148), (317, 130)), spots('#ff4a3c', 3.5, (300, 178))]
def small_(): return [win(700, 764, 30, 20, 11, 13, '#f0ffd98e'), spots('#eaffea', 5, (482, 123))]
def runway_(): return [spots('#50fff0c8', 9, *[(x, 13) for x in range(50, 1000, 100)]), spots('#fff6d8', 3.6, *[(x, 13) for x in range(50, 1000, 100)]), spots('#a0ffffff', 2, *[(x, -20) for x in range(25, 1000, 125)]), R('#ffd23f', 207, 253, 19, 32), M('#1f262c', box(222, 226, 22, 29), box(232, 238, 22, 29))]
def apron_(): return [spots('#60a8ff', 3, *[(x, 12) for x in range(60, 1000, 110)])]
def fields_(): return [spots('#c0ffd58a', 1.9, *[((i * 137 + i * i * 29) % 1000, 6 + i * 31 % 72) for i in range(90)]), spots('#e0ffe9b8', 2.4, *[(620 + (i * 47) % 130, 30 + i * 13 % 32) for i in range(34)])]

DES = ('#d9b083', '#cf9f74', '#dcb98f', '#c9966c', '#d6a97a', '#e0bd92', '#c98f68')
WOOD = ('#6f9468', '#7fa074', '#64895f', '#8aa878', '#5f845c', '#76996c', '#6b8f64')
TOWN = ('#a3ab9a', '#b4b3a6', '#93a089', '#aaa79c', '#9ba694', '#b9b6a8', '#8c9a84')
SNOW = ('#eaf0f4', '#dfe8ee', '#f2f6f8', '#d6e2ea', '#e6edf2', '#f6f9fa', '#dbe5ec')
none = lambda: []
ALL = dict(big=(big, big_), mid=(mid, mid_), small=(small, small_), runway=(runway, runway_), apron=(apron, apron_), sea=(sea, none), deck=(deck, none), clouds=(clouds, none), fields=(fields, fields_),
           fields_d=(lambda: fields(DES, '#d9b394', '#cfa077', '#b98560'), none), fields_m=(lambda: fields(WOOD, '#7f9f86', '#6a8f66'), none), fields_u=(lambda: fields(TOWN, '#a9b3a6', '#98a292'), fields_),
           fields_i=(lambda: fields(SNOW, '#dfe8ef', '#e6edf2', '#c3d5e0'), none))
def lines():
    o = ['U%s\t%s' % (k, '\t'.join(json.dumps(f(), separators=(',', ':')) for f in v)) for k, v in ALL.items()]
    assert all(l.isascii() for l in o)
    return o
if __name__ == '__main__':
    for l in lines(): print(len(l), l[:60].replace('\t', ' | '))
