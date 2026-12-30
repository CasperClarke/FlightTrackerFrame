"""Landing gear, lights and turning propellers of the side views, by shape. make_liveries.py puts them in the livery file, Livery.java draws them.

A new shape:  one line in GEAR when its wheels go up, or a name in FIXED when they are part of the drawing. Its lights
              place themselves; where one lands wrong, put it right in LAMPS. Its strobes flash as in FLASH, see below.
              A shape without either still works, it only shows no gear and no lights.
              Propellers and rotors drawn with prop(), blades() and tailrotor() are found and turn by themselves. With another
              number of blades than three, give it in BLADES.

GEAR: name: (length the drawing stands for, belly's height above the ground, nose wheel, main wheels, more), all in meters.
  nose wheel   (back from the nose, tire's height), or None
  main wheels  (back from the nose, tire's height, axles one behind the other, distance between them), one for each leg on the near side
  more         o  the leg hangs from a high engine, in front of the body
               s  the wheels stand half inside a pod on the body, with no leg to see
               d  a door plate on the main leg

The distance between nose and main wheels is from the FAA's Aircraft Characteristics Database (faa.gov, October 2024) where it
has the type; how far back the nose wheel stands, the tires and the belly's height are from published figures and by eye.
Corporate jets: both are measured on published side drawings instead, as a share of the length, because the database's distance
alone put the main wheels too far back. Check a new one the same way, against the door, the windows and the engine's intake.

The lines: G shape {"h": height with the wheels down, "under": steps drawn behind the aircraft, "over": in front of it,
  "lamps": {"tip": [x, y], "tail": [x, y], "beacon": [x, y, ...], "land": [x, y], "taxi": [x, y]},
  "flash": {"beacon": [cycle, start, ...], "strobe": [cycle, start, ...]},   in milliseconds
  "spin": {"still": [numbers of the shape's own steps that are left out while it turns], "props": [[x, y, blade's length, its width, blades], ...],
           "rotors": [[mast x, y, left end x, y, right end x, y, blades], ...], "tails": [[x, y, blade's length, its width, blades], ...]}}
Steps are those of shapes.py, and  w x y r  for a wheel. The flight stage decides what is out and lit; that is in the app.
Apps before 1.4 skip lines that start with G.
"""
import json, re

GEAR = {
 # Boeing, Airbus and regional airliners
 'b737': (33.6, 1.35, (4.0, .69), [(16.6, 1.13, 1, 0)], ''), 'b738': (39.5, 1.35, (4.0, .69), [(19.6, 1.13, 1, 0)], ''), 'b739': (42.1, 1.35, (4.0, .69), [(21.2, 1.13, 1, 0)], ''),
 'b38m': (39.5, 1.45, (4.0, .69), [(19.6, 1.13, 1, 0)], ''), 'b39m': (42.1, 1.45, (4.0, .69), [(21.2, 1.13, 1, 0)], ''), 'b733': (33.4, 1.25, (4.0, .69), [(16.4, 1.02, 1, 0)], ''),
 'a319': (33.8, 1.75, (5.07, .76), [(16.1, 1.17, 1, 0)], 'd'), 'a320': (37.6, 1.75, (5.07, .76), [(17.7, 1.17, 1, 0)], 'd'), 'a321': (44.5, 1.75, (5.07, .76), [(22.0, 1.27, 1, 0)], 'd'),
 'bcs': (38.7, 1.6, (3.4, .69), [(18.0, 1.07, 1, 0)], 'd'), 'e75': (31.7, 1.45, (3.6, .61), [(15.0, .97, 1, 0)], ''), 'e190': (36.2, 1.5, (3.6, .61), [(17.4, 1.04, 1, 0)], ''),
 'b752': (47.3, 2.2, (5.8, .79), [(24.1, 1.02, 2, 1.14)], 'd'), 'b763': (54.9, 2.1, (5.1, .94), [(27.9, 1.17, 2, 1.42)], 'd'),
 'b772': (63.7, 2.35, (5.9, 1.09), [(31.8, 1.27, 3, 1.45)], 'd'), 'b77w': (73.9, 2.4, (5.9, 1.09), [(37.1, 1.32, 3, 1.46)], 'd'),
 'b788': (56.7, 1.95, (5.3, 1.02), [(28.1, 1.27, 2, 1.46)], 'd'), 'b789': (62.8, 1.95, (5.3, 1.02), [(31.15, 1.37, 2, 1.51)], 'd'),
 'a332': (58.8, 2.1, (6.67, 1.05), [(28.86, 1.4, 2, 1.98)], 'd'), 'a333': (63.7, 2.1, (6.67, 1.05), [(32.06, 1.4, 2, 1.98)], 'd'),
 'a359': (66.8, 2.15, (4.6, 1.05), [(33.2, 1.4, 2, 2.04)], 'd'), 'a35k': (73.8, 2.15, (4.6, 1.05), [(37.1, 1.27, 3, 1.4)], 'd'), 'a346': (68, 2.1, (6.67, 1.05), [(34.2, 1.4, 2, 1.98)], 'd'),
 'b707': (45, 1.7, (4.4, .99), [(22.3, 1.17, 2, 1.42)], ''), 'a388': (72.7, 2.5, (4.97, 1.27), [(33.6, 1.4, 2, 1.7), (37.4, 1.4, 3, 1.7)], 'd'), 'md11': (59, 2.3, (8.2, 1.02), [(32.4, 1.37, 2, 1.63)], 'd'),
 'crj2': (24.2, .95, (3.0, .46), [(14.4, .74, 1, 0)], ''), 'crj7': (29.8, 1.05, (3.1, .53), [(18.1, .91, 1, 0)], ''), 'crj9': (33.6, 1.05, (3.1, .53), [(20.4, .91, 1, 0)], ''),
 'e145': (29.9, .9, (2.4, .48), [(16.85, .76, 1, 0)], ''), 'md80': (43, 1.15, (2.3, .66), [(23.4, 1.13, 1, 0)], ''), 'b712': (37.8, 1.1, (2.4, .66), [(20.0, 1.04, 1, 0)], ''),
 'atr': (27.2, .72, (1.7, .45), [(12.46, .86, 1, 0)], 's'), 'dh8': (32.8, 1.15, (1.6, .56), [(15.55, .84, 1, 0)], 'o'), 'saab': (19.7, 1.0, (1.4, .46), [(8.55, .62, 1, 0)], ''),
 # Military and outsize
 'fighter': (15.0, .95, (4.6, .46), [(8.6, .66, 1, 0)], ''), 'p3': (33.2, 1.35, (4.9, .76), [(13.9, 1.1, 1, 0)], ''), 'c130': (29.8, .62, (3.9, .99), [(13.7, 1.42, 2, 1.52)], 's'),
 'an124': (69, 1.3, (8.0, 1.12), [(31.5, 1.27, 5, 1.7)], 's'), 'c5': (75, 1.3, (9.2, 1.24), [(29.6, 1.24, 2, 1.6), (35.2, 1.24, 2, 1.6)], 's'), 'il76': (46.6, 1.2, (6.0, 1.1), [(20.4, 1.3, 2, 2.58)], 's'),
 'a400': (45.1, .95, (5.2, .94), [(18.6, 1.1, 3, 1.55)], 's'), 'kc390': (35.2, 1.0, (4.2, .8), [(15.5, 1.1, 2, 1.35)], 's'), 'c17': (53, 1.15, (6.2, 1.02), [(25.5, 1.27, 2, 2.5)], 's'),
 'b742': (70.7, 2.05, (7.9, 1.24), [(31.9, 1.24, 2, 1.47), (35.0, 1.24, 2, 1.47)], 'd'), 'b742f': (70.7, 2.05, (7.9, 1.24), [(31.9, 1.24, 2, 1.47), (35.0, 1.24, 2, 1.47)], 'd'), 
 'b744': (70.7, 2.05, (7.9, 1.24), [(31.9, 1.24, 2, 1.47), (35.0, 1.24, 2, 1.47)], 'd'), 'b744f': (70.7, 2.05, (7.9, 1.24), [(31.9, 1.24, 2, 1.47), (35.0, 1.24, 2, 1.47)], 'd'),
 'b748': (76.3, 2.1, (7.9, 1.32), [(35.9, 1.32, 2, 1.47), (39.0, 1.32, 2, 1.47)], 'd'), 'b748f': (76.3, 2.1, (7.9, 1.32), [(35.9, 1.32, 2, 1.47), (39.0, 1.32, 2, 1.47)], 'd'),
 'dreamlifter': (71.7, 2.05, (7.9, 1.24), [(31.9, 1.24, 2, 1.47), (35.0, 1.24, 2, 1.47)], 'd'), 'beluga': (56.2, 2.0, (6.5, 1.0), [(25.2, 1.24, 2, 1.4)], 'd'), 'belugaxl': (63.1, 2.1, (6.67, 1.05), [(32.06, 1.4, 2, 1.98)], 'd'),
 't38': (14.1, .75, (2.9, .46), [(8.6, .51, 1, 0)], ''), 'er2': (19.2, .75, None, [(7.6, .56, 1, 0), (14.2, .3, 1, 0)], ''), 'guppy': (43.8, 1.5, (3.0, .9), [(16.0, 1.42, 1, 0)], ''),
 'f15': (19.45, 1.0, (5.9, .56), [(11.3, .88, 1, 0)], ''), 'f18': (17.1, 1.0, (4.9, .56), [(10.4, .76, 1, 0)], ''), 'wb57': (21, 1.0, (4.2, .7), [(9.6, 1.1, 1, 0)], ''), 't34': (8.75, .55, (1.5, .4), [(3.85, .5, 1, 0)], ''),
 # Corporate jets
 'g1': (19.4, 1.15, (2.35, .55), [(8.5, .74, 1, 0)], ''), 'g280': (20.36, .95, (3.2, .45), [(10.95, .7, 1, 0)], 'd'), 'g100': (16.95, .75, (1.75, .4), [(9.0, .58, 1, 0)], ''), 'g150': (17.3, .8, (1.95, .42), [(9.1, .58, 1, 0)], ''),
 'g200': (19.0, 1.05, (3.1, .42), [(10.5, .64, 1, 0)], 'd'), 'g2': (24.35, 1.15, (2.3, .53), [(12.35, .86, 1, 0)], 'd'), 'g3': (25.3, 1.15, (2.4, .53), [(12.95, .86, 1, 0)], 'd'), 'g4': (26.9, 1.2, (2.45, .53), [(14.05, .86, 1, 0)], 'd'),
 'glf': (29.4, 1.25, (2.5, .53), [(16.0, .89, 1, 0)], 'd'), 'g5': (29.4, 1.25, (2.5, .53), [(16.0, .89, 1, 0)], 'd'), 'g650': (30.4, 1.3, (2.35, .53), [(15.9, .89, 1, 0)], 'd'), 'g700': (33.5, 1.3, (2.2, .53), [(17.3, .89, 1, 0)], 'd'), 'g400': (26.3, 1.2, (2.45, .53), [(14.0, .86, 1, 0)], 'd'),
 'g500': (27.8, 1.2, (2.5, .53), [(15.0, .86, 1, 0)], 'd'), 'g600': (29.3, 1.2, (2.5, .53), [(16.0, .86, 1, 0)], 'd'), 'global': (33.7, 1.3, (2.7, .53), [(17.2, .97, 1, 0)], 'd'),
 'cl60': (20.9, .95, (2.05, .46), [(9.9, .66, 1, 0)], ''), 'cl30': (20.9, .95, (2.1, .46), [(10.85, .66, 1, 0)], ''), 'citation': (19.3, .85, (1.95, .42), [(10.4, .66, 1, 0)], ''), 'latitude': (19.0, 1.05, (1.9, .46), [(10.15, .66, 1, 0)], ''),
 'praetor': (20.7, .95, (2.05, .46), [(10.85, .7, 1, 0)], 'd'), 'hawker': (15.6, .8, (1.55, .44), [(7.9, .6, 1, 0)], ''), 'cj': (14.5, .72, (1.6, .4), [(7.3, .56, 1, 0)], ''), 'xls': (16.0, .75, (1.5, .42), [(8.15, .56, 1, 0)], ''),
 'pc24': (16.86, .95, (1.6, .44), [(8.9, .62, 1, 0)], ''), 'hondajet': (12.53, .7, (1.25, .36), [(6.6, .46, 1, 0)], ''),
 'phenom': (15.9, .8, (1.55, .42), [(7.9, .56, 1, 0)], ''), 'lear': (17.0, .75, (1.8, .42), [(9.2, .56, 1, 0)], ''), 'falcon': (20.2, .95, (3.2, .44), [(10.5, .66, 1, 0)], 'd'), 'falcon3': (23.4, 1.0, (3.5, .44), [(13.3, .72, 1, 0)], 'd'),
 # Propeller aircraft whose wheels go up
 'kingair': (13.35, 1.05, (1.75, .56), [(6.3, .6, 1, 0)], ''), 'king350': (14.23, 1.05, (1.95, .56), [(6.9, .6, 1, 0)], ''), 'king90': (10.82, .95, (1.55, .46), [(5.3, .6, 1, 0)], ''),
 'pc12': (14.4, .95, (1.55, .45), [(5.05, .62, 1, 0)], ''), 'tbm': (10.7, .85, (1.4, .4), [(4.3, .5, 1, 0)], ''), 'baron': (9.1, .62, (1.1, .38), [(3.55, .46, 1, 0)], ''), 'seminole': (8.4, .6, (1.05, .36), [(3.6, .42, 1, 0)], ''),
 'c310': (9.74, .6, (1.5, .4), [(3.95, .48, 1, 0)], ''), 'osprey': (17.5, .62, (2.7, .5), [(8.7, .72, 1, 0)], 's'), 'mitchell': (16.1, 1.3, (1.5, .8), [(5.6, 1.18, 1, 0)], ''), 'warthog': (16.2, 1.1, (3.6, .6), [(7.6, .92, 1, 0)], ''),
 'b727': (46.7, 1.2, (4.4, .81), [(23.6, 1.24, 1, 0)], 'd'), 'bae146': (28.6, .7, (1.9, .7), [(12.9, .98, 1, 0)], 's'), 'c295': (24.5, .65, (2.3, .6), [(9.2, .9, 2, 1.25)], 's'), 'b52': (48.5, 1.2, (9.4, 1.42), [(10.9, 1.42, 1, 0), (24.3, 1.42, 1, 0)], ''),
 'goose': (11.7, 1.0, None, [(3.95, .8, 1, 0)], ''), 'a109': (13.0, .5, (3.1, .36), [(6.6, .45, 1, 0)], ''),
 'dc3': (19.65, 1.25, None, [(4.75, 1.15, 1, 0)], ''), 'beech18': (10.7, .95, None, [(2.5, .75, 1, 0)], ''), 'mustang': (9.93, .75, None, [(2.9, .69, 1, 0)], ''), 'texan': (8.94, .95, None, [(2.3, .69, 1, 0)], ''),
 'albatros': (12.13, .75, (2.7, .43), [(6.2, .61, 1, 0)], ''), 'mu2': (12.01, .55, (1.45, .4), [(6.5, .6, 1, 0)], 's'), 'avanti': (14.41, .75, (1.66, .42), [(7.46, .5, 1, 0)], ''),
 'skymaster': (9.07, .72, (1.45, .38), [(4.05, .45, 1, 0)], ''), 'tecnam': (8.7, .48, (.83, .33), [(3.78, .42, 1, 0)], ''), 'aw139': (15.4, .45, (2.1, .42), [(7.1, .6, 1, 0)], ''),
 'navajo': (9.94, .75, (1.1, .42), [(3.8, .55, 1, 0)], ''), 'bonanza': (8.4, .6, (.95, .36), [(3.0, .44, 1, 0)], ''), 'vtail': (8.0, .6, (.95, .36), [(3.0, .44, 1, 0)], ''), 'mooney': (7.9, .55, (.95, .36), [(2.95, .4, 1, 0)], ''),
}
# Wheels, floats or skids are in the drawing already.
FIXED = 'airship drone joby trike parachute apache cornell b429 huey s92 chinook icon lake gyro bell47 longez balloon biplane pitts cropduster aerobat ercoupe glider c150 c172 c206 taildragger caravan cub pa28 cirrus vision diamond rv otter courier r44 b407 ec35 twinheli h60 as350'.split()

# Lights that would land in the wrong place by themselves. See place().
LAMPS = {
 'b429': dict(tip=[485, 209]), 'huey': dict(tip=[467, 202]), 'bell47': dict(tail=[948, 180]), 'gyro': dict(tail=[956, 373]),
 'b407': dict(tip=[455, 185], land=[165, 232], taxi=[165, 232]), 'twinheli': dict(tip=[410, 205], land=[148, 268], taxi=[148, 268]),
 **{s: {k: [-900, -900] for k in ('tip', 'tail', 'beacon', 'land', 'taxi')} for s in ('glider', 'balloon')},  # Have none: out of the picture, because the app wants a place for each.
 'airship': dict(tip=[398, 179], tail=[972, 121], beacon=[871, 8, 518, 205], land=[203, 230], taxi=[203, 230]),  # On the engine, the tail, the fin and the belly, and under the cabin.
 'mu2': dict(beacon=[687, 118, 480, 279]),
 'r44': dict(tip=[400, 185], land=[255, 225], taxi=[255, 225]), 'ec35': dict(tip=[410, 190]),
}

# When a light flashes: how long a round takes and when in it each flash starts, in milliseconds. The rules ask for 40 to 100 a minute.
# Airbus strobes flash twice in a row, Boeing's once.
ONE, TWO = [1100, 0], [1150, 0, 170]
AIRBUS = 'a319 a320 a321 bcs a332 a333 a359 a35k a346 a388 a400 beluga belugaxl atr'.split()
LIGHT = 'airship drone joby c310 trike parachute apache mitchell goose cornell b429 a109 huey s92 chinook icon lake gyro bell47 dc3 beech18 mustang texan albatros mu2 avanti longez balloon biplane pitts cropduster aerobat skymaster ercoupe glider c150 c172 c206 taildragger caravan cub pa28 cirrus vision diamond rv otter courier r44 b407 ec35 twinheli h60 as350 aw139 tecnam baron seminole navajo bonanza vtail mooney tbm pc12 kingair king350 king90'.split()
RED = [1250, 550]

# Blades of a propeller or main rotor, where there aren't three. A tail rotor's are counted off the drawing.
BLADES = dict(joby=5, drone=2, apache=4, c295=6, c310=3, goose=3, cornell=2, b429=4, a109=4, huey=2, s92=4, icon=3, gyro=2, bell47=2, beech18=2, mustang=4, texan=2, avanti=5, longez=2, biplane=2, pitts=2, skymaster=2, ercoupe=2, cropduster=5, c150=2, c172=2, cub=2, pa28=2, rv=2, taildragger=2, vtail=2, seminole=2, kingair=4, king350=4, king90=4, pc12=5, tbm=5, atr=6, dh8=6, saab=4, c130=4, a400=8, p3=4, guppy=4, g1=4,
              r44=2, b407=4, twinheli=4, ec35=4, h60=4, aw139=5, tecnam=2)

METAL, SHINE, BRACE, PLATE, SEAM = '#b4bec8', '#f2f5f8', '#87929e', '#dbe1e7', '#66303c4a'

def flat(path):
    """The path as many short straight pieces."""
    out, at, start = [], (0, 0), (0, 0)
    for m in re.finditer(r'([MLCQZ])([^MLCQZ]*)', path):
        v = [float(t) for t in re.findall(r'-?\d*\.?\d+', m[2])]; p = list(zip(v[::2], v[1::2])); k = m[1]
        if k == 'M': at = start = p[0]; out.append((at, at)); p = p[1:]; k = 'L'
        if k == 'Z': out.append((at, start)); at = start
        n = {'L': 1, 'C': 3, 'Q': 2}.get(k)
        for i in range(0, len(p) if n else 0, n or 1):
            c = [at] + p[i:i + n]
            for s in range(1, 13 if n > 1 else 2):
                t = s / 12 if n > 1 else 1; q = c
                while len(q) > 1: q = [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t) for a, b in zip(q, q[1:])]
                out.append((at, q[0])); at = q[0]
    return out
def edges(path, x):
    """The top and bottom of the outline at x."""
    ys = [a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0]) for a, b in flat(path) if a[0] != b[0] and min(a[0], b[0]) <= x <= max(a[0], b[0])]
    return (min(ys), max(ys)) if ys else None

def gear(k, sh):
    L, clear, nose, mains, more = GEAR[k]; x0, y0, wide, tall = sh['b']
    # An airliner's box is as long as the drawing's length; the others are drawn 976 wide from 12 on.
    a, s = (x0, wide / L) if k in AIRLINERS else (12, 976 / L)
    low = y0 + tall; ground = low + clear * s; under, over = [], []
    f = lambda *v: ' '.join('%.1f' % t for t in v)
    def bar(o, x1, y1, x2, y2, c, w): o.append(['s', 'M%s L%s' % (f(x1, y1), f(x2, y2)), c, round(w, 1)])
    def plate(o, *p): d = 'M' + ' L'.join(f(*q) for q in p) + ' Z'; o += [['p', d, PLATE], ['s', d, SEAM, .9]]
    wheel = lambda o, x, y, r: o.append(['w', round(x, 1), round(y, 1), round(r, 1)])
    belly = lambda x: (edges(sh['body'], x) or (0, low))[1]
    if nose:
        x, d = nose; x = a + x * s; d *= s; axle = ground - d / 2; b = belly(x); w = max(2.4, d * .24); m = (b + axle) / 2
        bar(under, x + d * 1.1, b - d * .5, x + d * .06, m, BRACE, w * .6)
        bar(under, x + d * .14, b - d * .5, x, axle, METAL, w); bar(under, x + d * .05, m, x, axle, SHINE, w * .55)
        h = min(.55 * d, (axle - b) * .45); y1, y2 = belly(x - d) - .4 * d, belly(x + d) - .4 * d
        if h > 2 and L > 16: plate(under, (x - d, y1), (x + d, y2), (x + d * .8, b + h), (x - d * .85, b + h))
        wheel(under, x, axle, d / 2); taxi = [round(x - w / 2, 1), round(b + (axle - b) * .4, 1)]
    else: taxi = None
    for x, d, axles, apart in mains:
        x = a + x * s; d *= s; apart *= s; axle = ground - d / 2; o = over if 'o' in more else under
        b = belly(x) if 'o' not in more else sh['b'][1] + .2 * tall; w = max(3, .25 * d); m = (b + axle) / 2; e = (axles - 1) / 2 * apart
        if 's' not in more:
            bar(o, x - d * .95, b - .4 * d, x, m + .1 * d, BRACE, w * .5)
            if axles > 1: bar(o, x - e, axle, x + e, axle, '#7c8793', w * .8)
        for i in range(axles): wheel(o, x - e + i * apart, axle, d / 2)
        if 's' in more: continue
        bar(o, x + d * .1, b - .4 * d, x, axle, METAL, w); bar(o, x + d * .05, m, x, axle - (0 if axles > 1 else d * .25), SHINE, w * .55)
        if 'd' in more: plate(o, (x - d * .38, b - .4 * d), (x + d * .42, b - .4 * d), (x + d * .32, axle - d * .3), (x - d * .26, axle - d * .3))
    return round(ground + 5), under, over, taxi

def place(k, sh, taxi, wheels=()):
    """Where the lights are: the near wing tip, the tail's end, red beacons on the roof and belly, a landing light in the wing's root, and a taxi light on the nose wheel's leg."""
    x0, y0, wide, tall = sh['b']; low = y0 + tall; pts = lambda d: [p[1] for p in flat(d)]
    end = max(pts(sh['body'])); wing = None
    for t in sh['steps']:
        if t[0] != 'g': continue
        p = pts(t[1]); a, b = min(v[0] for v in p), max(v[0] for v in p); mid = (a + b) / 2
        if b - a > .1 * wide and x0 + .25 * wide < mid < x0 + .74 * wide and (wing is None or b - a > wing[1] - wing[0]): wing = (a, b, p)
    if wing: a, b, p = wing; tip = max(p); land = min(p); land = [land[0] + (b - a) * .12, edges(' '.join('%s%.2f %.2f' % ('L' if i else 'M', *v) for i, v in enumerate(p)) + ' Z', a + (b - a) * .12)[0] + 2]
    else: tip = (x0 + .6 * wide, low - .2 * tall); land = [x0 + .35 * wide, low - .1 * tall]
    for t in sh['steps']:
        if t[0] == 'wl': p = pts(t[1]); y = max(v[1] for v in p); u = min(v[1] for v in p); q = [v for v in p if v[1] > y - (y - u) * .45]; tip = (sum(v[0] for v in q) / len(q), sum(v[1] for v in q) / len(q))
    high = land[1] < y0 + .3 * tall and k not in ('b407', 'twinheli')  # A wing on the roof would hide the beacon there.
    r, l = x0 + (.62 if high else .44) * wide, x0 + .47 * wide
    legs = [t[1] for t in wheels if t[0] == 'w' and t[1] > x0 + .3 * wide]
    if legs and min(legs) - .03 * wide < l < max(legs) + .03 * wide: l = max(legs) + .06 * wide
    e = lambda x: edges(sh['body'], x) or (y0, low)
    out = dict(tip=list(tip), tail=[end[0] - 2, end[1]], beacon=[r, e(r)[0] - 1, l, e(l)[1] + 1], land=list(land), taxi=taxi or list(land))
    out.update(LAMPS.get(k, {}))
    return {a: [round(v, 1) for v in b] for a, b in out.items()}

def spin(k, sh):
    """What turns, read off the drawing: the four pieces of a propeller seen from the side, a rotor on its mast, and a tail rotor."""
    st = sh['steps']; col = [t[2] if t[0] in 'ps' else '' for t in st]; n = BLADES.get(k, 3); out = dict(still=[], props=[], rotors=[], tails=[])
    r1 = lambda *v: [round(t, 1) for t in v]
    for i, t in enumerate(st):
        if col[i:i + 4] == ['#8f9ba8', '#e9edf1'] * 2:
            p = [v[1] for v in flat(t[1])]; r = p[0][1] - min(v[1] for v in p); w = max(3.4, r * .075)
            out['props'].append(r1(p[0][0] + w * .45, p[0][1], r, w) + [n]); out['still'] += range(i, i + 4)
        elif col[i] == '#d0cfd8e1' or k == 'ec35' and i == 2:
            p = [v[1] for v in flat(t[1])]; a, b = min(p), max(p); m = [370.4, 69] if k == 'ec35' else p[1]
            out['rotors'].append(r1(*m, a[0], a[1] + 2, b[0], b[1] - 2) + [n]); out['still'] += [i, i + 1] if k == 'ec35' else [i]  # That one's blades have painted bands.
        elif t[0] == 's' and col[i] in ('#c8d1da', '#c3ccd4'):
            p = [v for q in flat(t[1]) for v in q]; x, y = [(min(v[j] for v in p) + max(v[j] for v in p)) / 2 for j in (0, 1)]
            out['tails'].append(r1(x, y, max(((v[0] - x) ** 2 + (v[1] - y) ** 2) ** .5 for v in p), t[3]) + [2 * t[1].count('M')]); out['still'].append(i)
    return {a: b for a, b in out.items() if b}

AIRLINERS = set()
def lines(shapes, airliners):
    """One line for each shape that is known here."""
    AIRLINERS.update(airliners); out = []
    for k, sh in shapes.items():
        if k in GEAR: h, under, over, taxi = gear(k, sh)
        elif k in FIXED: h, under, over, taxi = sh['h'], [], [], None
        else: print('No gear or lights yet:', k); continue
        o = dict(h=max(h, sh['h']), lamps=place(k, sh, taxi, under + over), flash=dict(beacon=RED, strobe=TWO if k in AIRBUS or k in LIGHT else ONE))
        if under: o['under'] = under
        if over: o['over'] = over
        turns = spin(k, sh)
        if turns: o['spin'] = turns
        out.append((k, o))
    return out
