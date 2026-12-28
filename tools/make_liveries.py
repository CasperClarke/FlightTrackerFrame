"""Builds assets/liveries.txt: side views, airline paint, and which goes with which aircraft.

Usage: python tools/make_liveries.py [preview.png]      (needs Pillow; the preview also needs Edge or Chrome)
The drawings are in tools/liveries/shapes.py and the paint in tools/liveries/airlines.py.
"""
import json, os, re, sys
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.join(here, 'liveries'))
from shapes import SHAPES
from airlines import A, OWN
assets = os.path.join(here, '..', 'assets')
tar = {t: v[0] for t, v in json.load(open(os.path.join(assets, 'aircraft.json'), encoding='utf-8'))['types'].items()}

# The first rule that fits wins. A type that fits none gets no picture: better than the wrong aircraft.
RULES = [('b733', 'B73[345]'), ('b737', 'B73[1267]|B37M|E737'), ('b738', 'B738|B38M|P8'), ('b739', 'B739|B39M|B3XM'), ('a319', 'A31[89]|A19N'), ('a320', 'A320|A20N|C919'), ('a321', 'A321|A21N'), ('bcs', 'BCS[13]'),
 ('e75', 'E170|E75[SL]'), ('e190', 'E19[05]|E29[05]|E275|SU95'), ('b752', 'B75[23]|T204'), ('b763', 'B76[234]'), ('b772', 'B772|B77L'), ('b77w', 'B773|B77W|B77[89]'), ('b788', 'B788'), ('b789', 'B789|B78X'),
 ('a332', 'A33[028]|A310|A30[06B]|A3ST'), ('a333', 'A33[39]'), ('a359', 'A359'), ('a35k', 'A35K'), ('a346', 'A34[2356]'), ('b707', 'B70[13]|K35[RET]|C135|R135|E3TF|E3CF|E6|DC8.?'), ('b748', 'B748'), ('b744', 'B74[1234DRS]'), ('a388', 'A388'), ('md11', 'MD11|DC10'),
 ('crj2', 'CRJ[12]'), ('crj9', 'CRJ[79X]'), ('e145', 'E135|E145|E45X|E35L'), ('md80', 'MD8[1-8]|MD90|DC9.?'), ('b712', 'B712|F100|F70'), ('atr', 'AT[47][2-6]|AT4[35]|F50'), ('dh8', 'DH8[A-D]'), ('saab', 'SF34|SB20|E120|JS[34][12]|SW4'),
 ('king', 'BE20|B350|BE30|BE9[LT]|B190|BE10|C90'), ('turbo', 'PC12'), ('twin', 'BE5[58]|BE60|PA3[0149]|PA44|PA23|C3[1-4]0|C4[012][1-5]|C414|DA42|DA62|P68|AC[56]0|PAY[1-4]|C425|C441'),
 ('cessna', 'C1[24578][025678]|C1[78][25]|C17[27]R|C18[025]|C20[5-8]|C210|C2[01]0|T206|T210|BL8|HUSK|CH7.|PA1[128]|J3|M[4-7]|C72R|C82[RS]|C77R|DV20|DHC2|CC1[18]|CC19|SHRK|KODI|EV97'),
 ('low', 'P28.|PA2[48]|PA3[28]|P32[RT]|PA46|P46T|M20.|M700|TBM[789]|BE3[356]|B36T|BE2[34]|BE19|SR2[02]|S22T|DA40|RV.*|AA[15]|COL[34]|LC4.|TOBA|TB[2M]0|DR40|LNC.|T6|CRUZ|SLG.|C162X'),
 ('bizl', 'GLF[2-6]|GL[5-8]T|GLEX|GA[4-8]C|CL30|CL35|CL60|F900|FA[5-8]X|FA50|F2TH|G280|GALX|C68A|C680|C700|C750|E545|E550|H25.|HA4T'),
 ('bizs', 'C25.|C5[0-6].|C65.|E50P|E55P|LJ.*|PRM1|BE40|ASTR|G150|FA[12]0|MU30|EA50|PC24|HDJT|SBR.'), ('fighter', 'F1[568]|F16|F18[HS]|F22A?|F35|VF35|F5|T38|EUFI|RFAL|MIR2|SB39|TOR|HAWK|AJET'), ('c130', 'C130|C30J'), ('c17', 'C17')]
HELI = {'helicopter', 'gazelle', 'dauphin', 's61', 'puma', 'blackhawk'}
types = {}
for t in sorted(set(tar) | {'P28A', 'P28R', 'P28B', 'P28T', 'P32R', 'PA28', 'K35R', 'K35E', 'C135', 'R135', 'E6', 'C919'}):
    hit = next((s for s, r in RULES if re.fullmatch(r, t)), None) or ('heli' if tar.get(t) in HELI else None)
    if hit: types.setdefault(hit, []).append(t)

# How the registry names who an aircraft is painted for.
NAMES = {'delta connection': 'DAL', 'delta air lines': 'DAL', 'american eagle': 'AAL', 'united express': 'UAL', 'federal express': 'FDX', 'united parcel service': 'UPS', 'amazon': 'PRIME', 'prime air': 'PRIME', 'alaska airlines': 'ASA', 'hawaiian airlines': 'HAL', 'air canada express': 'ACA', 'westjet encore': 'WJA', 'klm cityhopper': 'KLM', 'lufthansa cityline': 'DLH',
         'ba cityflyer': 'BAW', 'hop!': 'AFR', 'iberia express': 'IBE', 'qantaslink': 'QFA', 'latam': 'LAN', 'tam linhas': 'LAN', 'aeromexico connect': 'AMX', 'china cargo': 'CES', 'tui fly': 'TOM', 'wizz air': 'WZZ', 'dhl': 'BCS', 'united states coast guard': 'USCG', 'us coast guard': 'USCG',
         'atlas air': 'GTI', 'swiss international': 'SWR', 'all nippon': 'ANA', 'jetblue': 'JBU', 'southwest airlines': 'SWA'}
for k, v in A.items():
    n = v['name'].lower()
    if k in ('PLAIN', 'GREY') or not n: continue
    if ' ' in n and len(n) > 6: NAMES.setdefault(n, k)
    else: NAMES.setdefault(n + ' air', k); NAMES.setdefault('=' + n, k)  # "American Leasing" isn't American Airlines.
MILITARY = ['air force', 'navy', 'marine corps', 'army', 'national guard', 'luftwaffe', 'nato']

clean = lambda o: json.dumps(o, separators=(',', ':'), ensure_ascii=False)
L = []
for s, ts in types.items(): L.append('T %s %s' % (s, ' '.join(ts)))
for k, v in A.items():
    if k in ('PLAIN', 'GREY', 'USCG', 'PRIME'): continue
    L.append('C %s %s %s' % (k, k, v['iata'] or '-'))
    for a in v['also']: L.append('C %s %s %s' % (a, k, OWN.get(a, v['iata']) or '-'))
# Fly for several airlines: the registry says whose paint, and for the first two also whose flight number.
L += ['C SKW ? -', 'C RPA ? -']
L += ['L ' + c for c in ('GTI', 'ATN', 'ABX', 'SCX', 'HAL', 'ASA')]
for n, k in sorted(NAMES.items(), key=lambda x: -len(x[0])): L.append('N %s %s' % (k, n))
L += ['M ' + m for m in MILITARY]
shapes = {k: f() for k, f in SHAPES.items()}
for k, s in shapes.items(): L.append('S %s %s' % (k, clean({a: ([round(x, 1) for x in b] if isinstance(b, (list, tuple)) and a != 'steps' else [[round(x, 1) if isinstance(x, float) else x for x in t] for t in b] if a == 'steps' else b) for a, b in s.items()})))
for k, v in A.items(): L.append('A %s %s' % (k, clean({a: b for a, b in v.items() if a not in ('also', 'name') and b is not None})))
seen = set()
for l in L:
    if l[0] == 'C': c = l.split()[1]; assert c not in seen, 'twice: ' + c; seen.add(c)
with open(os.path.join(assets, 'liveries.txt'), 'w', encoding='utf-8', newline='\n') as f: f.write('\n'.join(L) + '\n')
print('%d liveries, %d airline codes, %d shapes for %d types, %d KB' % (len(A) - 3, len(seen), len(shapes), sum(map(len, types.values())), os.path.getsize(os.path.join(assets, 'liveries.txt')) // 1024))
if len(sys.argv) > 1:
    from preview import sheet
    sheet([(k + ' ' + v['name'], shapes['c130' if k == 'USCG' else 'a320'], v) for k, v in A.items()][:48], sys.argv[1], row=165)
