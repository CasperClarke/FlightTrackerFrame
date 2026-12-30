"""How fast cruise ships are near a port. Goes with the ways in ship_tracks.py: whoever makes or changes a way looks here too.

A line of PACES is  CODE|terminals|what|values
  CODE       a port, or * for all that have no line of their own
  terminals  as in ship_berths.py, with commas between them; nothing for all of the port
  what       away: leaving, by the distance from the berth along the way
             open: leaving, by the distance from where the way in ship_tracks.py begins, out at sea; before that the first one counts
             home: coming in, by the distance that is left to the berth
             turn: how many minutes longer it takes when it turns in the basin
  values     km,knots km,knots ... from 0 on, km going up, 2 to 30 of them; between two it changes evenly. 26 knots: as fast as at sea. For turn one number.
away counts only up to its last km. Of away and open, and of home, the lowest counts, and never more than the ship's speed at sea.
What a port has no line for comes from *, one kind at a time. A pier's own line goes before its port's.

tools/ports/tempo.py measures them. The lines for * are 114 departures and arrivals of December 2026.
Apps up to 1.14.0 skip all this.
"""
import ship_berths

PACES = """
*||away|0,0.8 0.1,1.8 0.25,2.5 0.5,3.5 1,6 1.5,8 2,9 3,10 5,11
*||open|0,11 2,13 5,16 8,18 15,26
*||home|0,0.8 0.1,1.7 0.25,2.5 0.5,3.7 1,6 2,8.5 3,9.7 5,10.7 8,11.5 12,12 20,13.5 30,16 45,26
*||turn|5
"""


def paces():
    """The lines for the app: (where, what, values). where is *, a port's code, or that and the middle of a berth."""
    out = []
    for l in PACES.strip().split('\n'):
        code, terminals, what, values = l.split('|')
        assert what in ('away', 'open', 'home', 'turn'), l
        if what == 'turn': assert 0 <= float(values) <= 60, l
        else:
            v = [tuple(map(float, p.split(','))) for p in values.split(' ')]
            assert 2 <= len(v) <= 30 and v[0][0] == 0 and all(a[0] + 0.01 <= b[0] <= 100 for a, b in zip(v, v[1:])) and all(0.3 <= b <= 30 for _, b in v), l
        rows = [r for a in (False, True) for r in ship_berths._rows(code, a)]
        assert code == '*' and not terminals or rows, 'no such port: ' + l
        for t in terminals.split(',') if terminals else ['']:
            if not t: out.append((code, what, values)); continue
            of = [r for r in rows if r[1] == t]
            assert of, 'no such terminal: ' + l
            out += [(code + ' ' + ','.join(r[3].split(',')[:2]), what, values) for r in of]
    assert len(set(o[:2] for o in out)) == len(out), 'twice the same'
    return out
