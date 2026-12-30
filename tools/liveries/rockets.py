"""The rockets, their launch pads and how the pads move. make_liveries.py puts them in the livery file.

ROCKETS, lines K in the file. One line for each kind, meters and seconds, with | between:

    name | first stage | second stage | top | boosters | fuel | boosters off, first stage off, in orbit | flags | pad

    name      As Launch Library calls it (rocket > configuration > full_name on ll.thespacedevs.com). The longest name that the
              rocket's begins with counts, so "Long March 3B" also draws a Long March 3B/E.
    stages    width,length,color
    top       F nose cone, D Dragon, B Starliner, O Orion, S Starship, T capsule with an escape tower, N blunt; then width,length,color
    boosters  how many,width,length,color, or nothing. # takes the number from the name, such as Vulcan VC4S.
    fuel      The flame: K kerosene, M methane, H hydrogen, S solid, Y storable. A second letter for the stages above, if they burn
              something else: KH. Versions before 1.10.0 only read the first.
    times     Only used where the launch list has no times for a launch.
    flags     L lands on legs, C is caught, X black band between the stages, W has wings and drops from an airplane,
              P boosters like cones, R Vulcan's swoosh
    pad       Empty for the usual one, or a kind and its numbers after a colon. Seconds count from liftoff:
              strongback:1.5,265,55,43.5,6   leans back 1.5 degrees 265 s before, for 55 s, then falls 43.5 degrees in 6 s
              catch:1,5                      a tower with catching arms; its hose arm starts to swing 1 s before, for 5 s
              arms:0.5,3.5                   a tower whose arms start to swing away 0.5 s before, for 3.5 s
              tulip:48,4                     arms that open like a flower, 48 degrees in 4 s
              none                           nothing but the mount and PIECES
              and +name at the end to add the pieces of that name, such as arms+vandenberg

PIECES, lines J. Anything more to draw on a rocket or beside it:

    owner | layer | color | path | x,y | moves

    owner     a rocket's name as above, or the name after the + of a pad
    layer     b behind the rocket, f in front of it, 1 on its first stage, 2 on what is above that
    path      as in SVG, in meters: 0,0 is the middle of the rocket's foot, up is negative. For layer 2, 0,0 is the foot of the second stage.
    x,y       the point it turns around
    moves     degrees,right,down,from,until with ; between: how far it goes and from which second to which. Not for layers 1 and 2.
              A second line of the same kind can undo the first one, for something that opens and closes.

The app has its own copy of ROCKETS in Rocket.java, for when a file has none. A line here goes before the one there.
"""
import re

ROCKETS = [
    # American
    'Falcon 9|3.7,42,f2f2f0|3.7,14,f2f2f0|F,5.2,13.2,f2f2f0||K|0,146,519|LX',
    'Falcon Heavy|3.7,42,f2f2f0|3.7,14,f2f2f0|F,5.2,13.2,f2f2f0|2,3.7,44,f2f2f0|K|147,231,520|LX',
    'Starship|9,72,b9bec3|9,1,b9bec3|S,9,51,b9bec3||M|0,140,490|C',
    'Super Heavy|9,72,b9bec3|9,1,b9bec3|S,9,51,b9bec3||M|0,140,490|C',
    'New Glenn|7,57,f0f2f5|7,16,f0f2f5|F,7,22,f0f2f5||M|0,190,780|L',
    'Vulcan|5.4,33,f3f1ee|5.4,12,f3f1ee|F,5.4,16,f3f1ee|#,1.6,22,f3f1ee|M|110,295,640|R',
    'Atlas V|3.8,32,b5713a|3.1,11,f0f0f0|F,5.4,20,f0f0f0|5,1.6,17,f0f0f0|K|105,262,720|',
    'Atlas V N|3.8,32,b5713a|3.1,11,f0f0f0|B,4.6,7,d9dde0|2,1.6,17,f0f0f0|K|140,268,715|',
    'Space Launch System|8.4,65,d07a35|5.1,12,f0f0f0|O,5,20,f0f0f0|2,3.7,54,f0f0f0|H|132,485,490|',
    'Electron|1.2,12.1,1c1e22|1.2,2.6,1c1e22|F,1.2,2.6,1c1e22||K|0,146,555|',
    'Neutron|7,28,3a3634|6,4,3a3634|N,6,11,3a3634||M|0,150,520|L',
    'Firefly Alpha|1.8,18,2a2c30|1.8,6,2a2c30|F,2.2,5.5,f2f3f3||K|0,163,480|',
    'Minotaur|2.3,14,e9e9e4|2.3,4,e9e9e4|F,2.3,6,e9e9e4||S|0,60,900|',
    'Minotaur IV|2.3,14,e9e9e4|2.3,4,e9e9e4|F,2.3,6,e9e9e4||S|0,60,900|',
    'Minotaur I|1.7,11,e8b81e|1.3,3,e9e9e4|F,1.3,5,e9e9e4||S|0,61,700|',
    'Minotaur-C|2.3,13,e9e9e4|1.3,9,e9e9e4|F,2.3,7,e9e9e4||S|0,80,800|',
    'Pegasus|1.3,9,f2f2f0|1.3,4,f2f2f0|F,1.3,3,f2f2f0||S|0,77,560|W',
    'Astra Rocket|1.8,14,b9b7b0|1.8,2,b9b7b0|F,1.8,3,ececec||K|0,170,520|',
    'Nova|4.2,26,b4b7b9|4.2,5,f0f1f1|F,4.2,9,f0f1f1||M|0,150,520|L',
    'Terran R|5.5,49,f0f0f0|5.5,14,f0f0f0|F,5.5,20,f0f0f0||M|0,160,540|L',
    # Elsewhere
    'Ariane 6|5.4,31,f1efe9|5.4,11,f1efe9|F,5.4,20,f1efe9|#,3.4,14,f1efe9|H|137,470,1080|',
    'Vega|3.4,12,f1efe9|2.4,12,f1efe9|F,3.3,9.5,f1efe9||S|0,142,900|',
    'Soyuz|2.9,28,c98a4b|2.7,7,8b9a86|F,3.9,11,eeeeea|4,2.6,19,8b9a86|K|118,287,528|P',
    'Soyuz 2.1b|2.9,28,c98a4b|2.7,7,8b9a86|F,3.9,11,eeeeea|4,2.6,19,8b9a86|K|118,287,528|P',
    'Soyuz-5|4.1,40,f0f0f0|4.1,11,f0f0f0|F,4.1,11,f0f0f0||K|0,170,560|',
    'Angara 1|2.9,26,f0f0f0|2.7,7,f0f0f0|F,2.9,9,f0f0f0||K|0,235,560|',
    'Angara A5|2.9,26,f0f0f0|3.6,14,f0f0f0|F,4.4,14,f0f0f0|4,2.9,25,f0f0f0|K|214,325,750|',
    'Proton|6.6,21,d3d6d9|4.1,21,eceeec|F,4.4,15,eceeec||Y|0,122,585|',
    'Long March|3.35,28,f0f0f0|3.35,12,f0f0f0|F,3.4,8,f0f0f0||Y|0,155,600|',
    'Long March 2F|3.35,28,f0f0f0|3.35,14,f0f0f0|T,3.4,8,f0f0f0|4,2.25,15,f0f0f0|Y|155,160,585|',
    'Long March 3B|3.35,26,f0f0f0|3.35,20,f0f0f0|F,4,9.5,f0f0f0|4,2.25,16,f0f0f0|Y|140,158,620|',
    'Long March 3C|3.35,26,f0f0f0|3.35,20,f0f0f0|F,4,9.5,f0f0f0|2,2.25,16,f0f0f0|Y|127,146,620|',
    'Long March 5|5,33,f0f0f0|5,12,f0f0f0|F,5.2,14,f0f0f0|4,3.35,27,f0f0f0|H|175,465,760|',
    'Long March 5B|5,33,f0f0f0|5,1,f0f0f0|F,5.2,20,f0f0f0|4,3.35,27,f0f0f0|H|175,480,490|',
    'Long March 6|3.35,15,f0f0f0|2.25,8,f0f0f0|F,2.6,6,f0f0f0||K|0,155,900|',
    'Long March 6A|3.35,28,f0f0f0|3.35,10,f0f0f0|F,4.2,12,f0f0f0|4,2,14,f0f0f0|K|115,180,620|',
    'Long March 7|3.35,28,f0f0f0|3.35,11,f0f0f0|F,4.2,13,f0f0f0|4,2.25,27,f0f0f0|K|175,186,600|',
    'Long March 8|3.35,28,f0f0f0|3.35,10,f0f0f0|F,4.2,12,f0f0f0|2,2.25,27,f0f0f0|K|160,175,600|',
    'Long March 8A|3.35,28,f0f0f0|3.35,12,f0f0f0|F,5.2,12,f0f0f0|2,2.25,27,f0f0f0|K|160,175,600|',
    'Long March 10|5,43,f0f0f0|5,22,f0f0f0|T,5,16,f0f0f0|2,5,46,f0f0f0|K|155,185,600|',
    'Long March 10A|5,43,f0f0f0|5,14,f0f0f0|F,5,12,f0f0f0||K|0,170,560|L',
    'Long March 10B|5,43,f0f0f0|5,14,f0f0f0|F,5,12,f0f0f0||K|0,170,560|L',
    'Long March 11|2,14,f0f0f0|2,4,f0f0f0|F,2,4,f0f0f0||S|0,71,700|',
    'Long March 12|3.8,40,f0f0f0|3.8,11,f0f0f0|F,5.2,12,f0f0f0||K|0,170,560|',
    'Kuaizhou|1.4,13,f0f0f0|1.4,4,f0f0f0|F,1.4,4,f0f0f0||S|0,65,800|',
    'Kinetica 1|2.65,18,f0f0f0|2.65,6,f0f0f0|F,2.65,7,f0f0f0||S|0,80,800|',
    'Kinetica 2|3.35,33,f0f0f0|3.35,9,f0f0f0|F,4.2,11,f0f0f0|2,3.35,33,f0f0f0|K|160,190,560|',
    'Ceres|1.4,12,f0f0f0|1.4,4,f0f0f0|F,1.4,4,f0f0f0||S|0,75,750|',
    'Smart Dragon|2.65,18,f0f0f0|2.65,6,f0f0f0|F,3.3,8,f0f0f0||S|0,80,800|',
    'Zhuque-2|3.35,34,f0f0f0|3.35,8,f0f0f0|F,3.35,8,f0f0f0||M|0,170,620|',
    'Zhuque-3|4.5,45,aeb8c0|4.5,9,8795a0|F,4.5,12,c3c7cb||M|0,150,560|L',
    'Tianlong|3.8,45,f0f0f0|3.8,11,f0f0f0|F,4.2,14,f0f0f0||K|0,160,560|',
    'H3|5.3,37,d9963c|5.3,11,b6ac5e|F,5.2,14,f0f0f0|#,2.5,14.6,f0f0f0|H|116,300,1000|',
    'Epsilon|2.6,14,f0f0f0|2.5,5,f0f0f0|F,2.6,8,f0f0f0||S|0,110,900|',
    'Kii|1.35,11,f0f0f0|1.35,3,f0f0f0|F,1.5,4,f0f0f0||S|0,95,900|',
    'PSLV|2.8,20,f1ece2|2.8,15,8c2f2c|F,3.2,8.3,f0f0f0|6,1,12,f0f0f0|S|92,110,1000|',
    'GSLV|2.8,20,f1ece2|2.8,19,f1ece2|F,4,8.6,f0f0f0|4,2.1,20,f0f0f0|Y|150,152,1050|',
    'Launch Vehicle Mark-3|4,22,efe9de|4,14,2b2b2d|F,5,10.7,f0f0f0|2,3.2,26,efe9de|Y|134,315,970|',
    'SSLV|2,19,f0f0f0|2,8,f0f0f0|F,2,6,f0f0f0||S|0,110,750|',
    'Vikram|1.7,12,f0f2f4|1.7,6,f0f0f0|F,1.7,4,f0f0f0||S|0,80,700|',
    'KSLV-2|3.5,22,f0f0f0|2.6,16,f0f0f0|F,2.6,9,f0f0f0||K|0,127,970|',
    'Spectrum|2,18,26292c|2,5,26292c|F,2,5,f0f0f0||K|0,155,550|',
    'Eris|2,16,f0f0f0|1.5,4,f0f0f0|F,1.5,5,f0f0f0||K|0,160,550|',
]

PIECES = [
]

def part(s, least):
    w, h, c = s.split(',')
    assert 0.3 < float(w) < 20 and least <= float(h) < 200 and re.fullmatch('[0-9a-f]{6}', c), s

def check(line):
    """The same rules as Rocket.take in the app, which leaves out a line that breaks one."""
    name, first, second, top, boosters, fuel, times, flags, *pad = line.split('|')
    assert len(name) > 1 and len(pad) < 2
    part(first, 3); part(second, 0); part(top[2:], 1)
    assert top[0] in 'FDBOSTN' and top[1] == ',' and re.fullmatch('[KMHSY]{1,2}', fuel) and set(flags) <= set('LCXWPR')
    if boosters:
        many, rest = boosters.split(',', 1); part(rest, 3)
        assert many == '#' and name in ('Vulcan', 'H3', 'Ariane 6') or many.isdigit() and int(many) < 10, 'boosters'
    apart, burnt, orbit = map(int, times.split(','))
    assert 0 <= apart <= burnt < orbit <= 2400 and burnt >= 20, 'times'
    if pad and pad[0]:
        kind, _, numbers = pad[0].split('+')[0].partition(':')
        n = [float(x) for x in numbers.split(',')] if numbers else []
        spans = {'strongback': (5, (2, 4)), 'catch': (2, (1,)), 'arms': (2, (1,)), 'tulip': (2, (1,)), 'none': (0, ()), '': (0, ())}
        assert kind in spans and len(n) <= spans[kind][0], 'pad'
        assert all(n[i] > 0 for i in spans[kind][1] if i < len(n)), 'a move that takes no time'

def check_piece(line, owners):
    owner, layer, color, path, middle, moves = line.split('|')
    assert owner in owners, 'nobody has it: ' + owner
    assert layer in tuple('bf12') and re.fullmatch('[0-9a-f]{6}', color) and re.fullmatch(r'M[-MLHVCSQTAZmlhvcsqtaz0-9., ]+', path) and len(path) <= 4000, line
    assert not middle or len([float(x) for x in middle.split(',')]) == 2, line
    for m in filter(None, moves.split(';')):
        a, x, y, since, until = map(float, m.split(','))
        assert until > since and layer in 'bf', line

def lines():
    names = [r.split('|')[0] for r in ROCKETS]
    assert len(set(names)) == len(names), 'a rocket is there twice'
    for r in ROCKETS:
        try: check(r)
        except (AssertionError, ValueError) as e: raise SystemExit('rockets.py: %s\n%s' % (e or 'a number is off', r))
    owners = set(names) | {r.split('|')[8].split('+')[1] for r in ROCKETS if '+' in r}
    for p in PIECES: check_piece(p, owners)
    assert len(PIECES) <= 200
    return ['K ' + r for r in ROCKETS] + ['J ' + p for p in PIECES]
