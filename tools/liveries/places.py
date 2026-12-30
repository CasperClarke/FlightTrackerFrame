"""Where rockets land, the tower that catches, and Santa's sleigh: drawings in lines E, written like those in spacecraft.py. App 1.14.0 and later use them.

    drone ship           seen from the side, 0,0 the middle of its deck, up is negative, in meters. It rocks by itself.
    drone ship lamps     the same place, only drawn at night, on top of it
    <name>               a ship or pad with a look of its own, by its name in Launch Library (landing > landing_location > name), such as
                         "Jacklyn" or "Landing Zone 40"; and "<name> lamps"
    landing pad          0,0 is the ground in its middle
    catch tower          0,0 is the ground below its middle
    catch arm near/far   drawn shut, 0,0 where it meets the carriage, its end 40 to the right. The app opens it.
    catch carriage       what rides up and down the tower with the arms, 0,0 the height of the arms, in the middle of the tower
    <rocket> mount       what a rocket stands on instead of the usual one, 0,0 the ground below its middle
    <rocket> leg         one leg, folded, on the right side, 0,0 where it turns; needs a line in LEGS of tables.py
    <rocket> fins        what stands out for steering on its way down, 0,0 the middle of its foot
    sleigh               flying to the right, about 180 wide, 0,0 its middle
    sleigh nose          Rudolph's nose, drawn on top while it is lit
"""
from spacecraft import n, box, oval


def shape(color, *p): return color + ' M' + 'L'.join('%s %s' % (n(p[i]), n(p[i + 1])) for i in range(0, len(p), 2)) + 'Z'
def bar(x0, y0, x1, y1, wide, color): return '%s~%s M%s %sL%s %s' % (color, n(wide), n(x0), n(y0), n(x1), n(y1))
def bars(color, wide, lines): return '%s~%s %s' % (color, n(wide), ''.join('M%s %sL%s %s' % tuple(map(n, l)) for l in lines))
def dark(color, k): return ''.join('%02x' % round(int(color[i:i + 2], 16) * (1 - k)) for i in (0, 2, 4))


def lattice(x, ground, wide, tall, color):
    """A tower of steel beams."""
    l, r, bit, step, cross, y = x - wide / 2, x + wide / 2, wide * .09, wide * 1.05, [], ground
    while y > ground - tall + step * .4:
        up = max(ground - tall, y - step)
        cross += [(l, y, r, up), (r, y, l, up), (l, up, r, up)]
        y -= step
    return ['70' + dark(color, .45) + ' ' + box(l, ground - tall, r, ground), bars(color, bit * .7, cross), bars(color, bit, [(l, ground, l, ground - tall), (r, ground, r, ground - tall)])]


SHIP = [shape('2f353c', -44, 0, 44, 0, 39, 6.5, -39, 6.5), '596069 ' + box(-46, -.6, 46, .9),
        '767f88 ' + box(-42, -5.4, -34, -.6) + box(34, -5.4, 42, -.6), '2b3036 ' + box(-41, -4.2, -35, -3.2) + box(35, -4.2, 41, -3.2)]
LAMPS = ['50fff1c0 ' + oval(-32, -2, 3.2, 3.2) + oval(32, -2, 3.2, 3.2), 'fff6d8 ' + oval(-32, -2, .8, .8) + oval(32, -2, .8, .8)]
PAD = ['777c80 ' + box(-34, -.4, 34, 1.6), 'a7acb0 ' + box(-30, -.4, 30, .3), 'd9b13b ' + box(-4, -.4, 4, .3)]
TOWER = lattice(0, 0, 11, 146, '6d747c') + ['3a4149 ' + box(-7, -6, 7, 0)]
NEAR = [bar(0, 1, 40, 1, 3.4, '79828c'), bar(0, 4.4, 20, 2.6, 1, 'b4bbc2')]
FAR = [bar(0, 0, 40, 0, 3, '515962')]
CARRIAGE = ['3f464e ' + box(-7.5, -4, 7.5, 5)]


# ---------------------------------------------------------------- Santa. Not on the map but on Christmas Eve.
def moved(path, x, y):
    """A path of M, L, C and Z, somewhere else."""
    import re
    out, i = [], 0
    for t in re.findall(r'[MLCZ]|-?[\d.]+', path):
        if t.isalpha(): out.append(t); i = 0
        else: out.append(n(float(t) + (y if i % 2 else x))); i += 1
    return ''.join(t if t.isalpha() or out[k - 1].isalpha() else ' ' + t for k, t in enumerate(out))


def reindeer(x, y, far=False, first=False):
    fur, horn = ('85583a', 'b79a72') if far else ('a9744a', 'e0c79a')
    at = lambda p: moved(p, x - 12, y)
    return [fur + '~2 ' + at('M8 0L15 4L20 2M5 1L11 7L16 7M-8 1L-14 6L-20 5M-10 0L-17 3L-22 1'),
            horn + '~1.3 ' + at('M14 -16C13 -20 10 -22 8 -23M12 -20L13 -24M14 -16C16 -20 15 -23 17 -26M15.5 -21L19 -22'),
            fur + ' ' + at('M-11 -4C-6 -7 3 -6 7 -7C10 -10 11 -14 14 -16C17 -18 21 -15 23 -13C22 -11 19 -11 17 -11C16 -6 14 -1 9 1C3 3 -5 3 -10 2C-13 1 -14 -2 -11 -4Z'),
            ('8a2a24 ' if first else '4a3020 ') + oval(x + 11, y - 13, *[3 if first else 1.4] * 2), 'd2322d~1.8 ' + at('M8 -7.5L10.5 0')]


def sleigh():
    at = lambda p: moved(p, -12, 0)
    return ['f2c14e~1 ' + at('M-24 -11L78 -6M-16 6L72 -2'), *reindeer(11, -3, True), *reindeer(46, -5, True), *reindeer(5, 0), *reindeer(40, -2), *reindeer(76, -4, first=True),
            '7d5a36 ' + at('M-69 -14C-76 -26 -66 -36 -57 -33C-48 -34 -45 -20 -50 -8L-58 -12Z'), 'd2322d ' + at('M-50 -3C-51 -14 -46 -20 -40 -20C-34 -20 -29 -13 -30 -3Z'),
            'f3c9a5 ' + oval(-49, -25, 5.5, 5.5), 'fbf7f0 ' + at('M-42 -25C-41 -16 -34 -15 -32 -22L-33 -25Z'),
            'd2322d ' + at('M-44 -27C-43 -36 -37 -38 -33 -29ZM-43 -33C-48 -36 -51 -32 -51 -28L-48 -28C-48 -31 -46 -31 -43 -29Z'), 'fbf7f0~3 ' + at('M-43.5 -28L-32.5 -29'),
            'fbf7f0 ' + oval(-61.5, -27, 2.4, 2.4), '9c1f1c~5 ' + at('M-40 -14L-30 -9L-24 -11'),
            'd2322d ' + at('M-72 -8C-74 -2 -70 9 -60 10L-32 10C-24 10 -20 4 -19 -4C-15 -5 -14 -11 -18 -12C-24 -13 -24 -4 -30 -3L-46 -3C-52 -4 -56 -10 -57 -16C-62 -20 -71 -17 -72 -8Z'),
            'f2c14e~2 ' + at('M-72 -9C-71 -17 -62 -20 -57 -16C-56 -10 -52 -4 -46 -3L-30 -3C-24 -4 -24 -13 -18 -12'),
            'f2c14e~2.2 ' + at('M-76 14C-74 18 -70 18 -66 18L-24 18C-14 18 -10 12 -13 6M-60 10L-62 18M-34 10L-32 18')]


PLACES = {'drone ship': (92, SHIP), 'drone ship lamps': (92, LAMPS), 'landing pad': (68, PAD), 'catch tower': (14, TOWER), 'catch arm near': (40, NEAR), 'catch arm far': (40, FAR),
          'catch carriage': (15, CARRIAGE), 'sleigh': (180, sleigh()), 'sleigh nose': (16, ['40ff3b30 ' + oval(87, -17, 8, 8), 'ff3b30 ' + oval(87, -17, 3, 3)])}


def lines(rockets):
    """rockets: their names, to find a slip in "<rocket> leg"."""
    from tables import LEGS
    names = {r.split('|')[0] for r in rockets}
    for p in PLACES:
        for part in (' mount', ' leg', ' fins'): assert not p.endswith(part) or p[:-len(part)] in names, 'no such rocket: ' + p
        assert not p.endswith(' leg') or p[:-4] in {l[0] for l in LEGS}, 'no line in LEGS: ' + p
    return ['E %s|%g|%s' % (name, across, '|'.join(steps)) for name, (across, steps) in PLACES.items()]
