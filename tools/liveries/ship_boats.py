"""Small boats and what belongs to them, where ships lie at anchor. The app (from 1.14.0) looks for them by their names, as classes of ships:
  tender    the boat that takes people ashore, bow left like every ship; the app turns it round. It fills x 100 to 900, and at most SKY upwards.
  pontoon   what floats at the ship's side, with the open door in the hull above it. The door must fit a white hull and a dark one.
Older apps don't use them, but check that they can be drawn."""
from ships import *


def tender():
    q = [(112, 74), (150, 22, 214, 0), (850, 0), (878, 8, 884, 30), (888, 68)]
    house = [(196, 70), (236, 158), (262, 168), (812, 168), (838, 150), (852, 70)]
    o = [S('#dfe5e9', 9, (560, 168), (556, 222)), S('#dfe5e9', 7, (524, 205), (590, 205)), P('#e4572e', (556, 222), (612, 214), (558, 205))]
    o += [G('#f58a3c', '#d9601f', 168, 70, *house), H('#30ffffff', '#00ffffff', 230, 520, *house)]
    o += [P('#22313c', (222, 104), (240, 146), (306, 146), (306, 104))] + [P('#22313c', (x, 104), (x, 146), (x + 66, 146), (x + 66, 104)) for x in range(326, 760, 86)]
    o += [P('#8fb4c6', (234, 118), (244, 142), (262, 142), (252, 118))] + [P('#8fb4c6', (x + 8, 116), (x + 22, 142), (x + 40, 142), (x + 26, 116)) for x in range(326, 760, 86)]
    o += [R('#fdf3ea', 250, 824, 164, 174), G('#ffffff', '#cbd5dc', 74, 0, *q), S('#e4572e', 9, (128, 56), (884, 50)), S('#5b6a75', 7, (116, 73), (888, 68))]
    o += [P('#2b3138', *circle(x, 38, 11)) for x in (300, 450, 600, 750)]
    return o + [R('#2c5f86', 176, 868, 0, 9)]
def tender_top():
    b = 150
    hull = [(108, 0), (170, b * .8, 330, b), (850, b), (888, b * .9, 890, 0), (888, -b * .9, 850, -b), (330, -b), (170, -b * .8, 108, 0)]
    roof = [(262, 0), (270, b * .62, 340, b * .72), (820, b * .72), (820, -b * .72), (340, -b * .72), (270, -b * .62, 262, 0)]
    return [G('#ffffff', '#ccd6dc', b, -b, *hull), G('#f58a3c', '#d9601f', b * .72, -b * .72, *roof), S('#fdf3ea', 12, (350, 0), (810, 0)), P('#22313c', (276, b * .5), (300, b * .62), (300, -b * .62), (276, -b * .5))]


def pontoon():
    o = [RG('#1b252d', '#3a4a55', 420, 560, 66, 196), S('#f4f6f6', 8, (420, 66), (420, 196), (560, 196), (560, 66)), R('#ffd98a', 440, 540, 176, 186)]
    o += [P('#cfd8dd', (420, 66), (560, 66), (660, 44), (380, 44))]
    o += [G('#e8edef', '#a9b5bd', 44, 6, (60, 6), (60, 44), (940, 44), (940, 6)), R('#2b3138', 60, 940, 6, 18), S('#f0b51f', 7, (60, 44), (940, 44))]
    for x in (90, 230, 770, 910): o += [S('#8a97a0', 7, (x, 44), (x, 92))]
    return o + [S('#8a97a0', 6, (90, 90), (230, 90)), S('#8a97a0', 6, (770, 90), (910, 90))]
def pontoon_top(): return [slab(60, 940, -120, 120, '#d5dde1', 10)]


BOATS = {'tender': (tender, tender_top, 13, 4), 'pontoon': (pontoon, pontoon_top, 9, 3)}
