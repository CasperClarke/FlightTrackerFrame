"""Stations and tracks for the trains, for make_liveries.py. tracks.txt holds them, one a line:

  ZS<code>  name  latitude  longitude  [b]  a station; codes as Amtraker has them; b where many trains stop
  ZT<code>  <code>  points  landscape      the track from one station to the next one on the line, as an "encoded polyline" with five decimals;
                                           landscape: "0m,120p", from which km on which of the ZL lines is behind it

Apps before the one with trains skip these lines.
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def lines():
    path = os.path.join(HERE, 'tracks.txt')
    if not os.path.exists(path): return []
    out = [l for l in open(path, encoding='utf-8').read().split('\n') if l and l[0] != '#']
    known = {l[2:].split('\t')[0] for l in out if l.startswith('ZS')}
    for l in out:
        f = l[2:].split('\t')
        assert l[:2] in ('ZS', 'ZT') and len(f) in ((4, 5) if l[1] == 'S' else (4,)), l[:60]
        if l[1] == 'T': assert f[0] in known and f[1] in known and all(63 <= ord(c) < 127 for c in f[2]), l[:60]
    return out
