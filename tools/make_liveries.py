"""Builds assets/liveries.txt: side views, airline paint, and which goes with which aircraft.

Usage: python tools/make_liveries.py [preview.png]      (needs Pillow and fonttools; the preview also needs Edge or Chrome)
The drawings are in tools/liveries/shapes.py (airliners) and private.py, and the paint in airlines.py, houses.py (makers,
fleets and single private aircraft), nasa.py (NASA's shapes and paint) and special.py (special liveries by tail number).
The same aircraft from above are in above.py, and the side views' landing gear and lights in gear.py.
Rockets, spacecraft, landing places, lists such as launch sites, ships and ports: docs/drawings/README.md says which file has what.
"""
import datetime, json, os, re, sys
here = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, os.path.join(here, 'liveries'))
from shapes import SHAPES
from private import PRIVATE, JUMBOS
from airlines import A, OWN
from houses import MAKERS, FLEETS, FLEET_NAMES, TAILS
import nasa, special, frontier, regional
A['NASHE']['top'] = {'hull': ['#f7f9fb']}  # The lines of NASA's 737 are only on its side.
TAILS.update(nasa.TAILS); TAILS.update(special.TAILS)
assets = os.path.join(here, '..', 'assets')
tar = {t: v[0] for t, v in json.load(open(os.path.join(assets, 'aircraft.json'), encoding='utf-8'))['types'].items()}

# The first rule that fits wins. A type that fits none gets no picture: better than the wrong aircraft.
RULES = [('airship', 'SHIP'), ('drone', 'DRON'), ('joby', 'JAS4'), ('caravan', 'DH3T'), ('c310', 'C310|C320'), ('trike', 'ULAC|TRIK'), ('parachute', 'PARA'), ('apache', 'H64|A129|TIGR'), ('osprey', 'V22'), ('mitchell', 'B25'), ('warthog', 'A10'), ('b727', 'B72[12]'), ('bae146', 'B46[123]|RJ[178][0H]|RJ85'), ('c295', 'C295|CN35|C27J|AN32|AN26|AN24|C212'), ('b52', 'B52'),
 ('pa28', 'WT9|G115|A210|EUPA|PNR[23]|D11|Z4[23]|BR23|BREZ|DR10|MCR[14]|AURA|SD4|DR30|HR20|D140|TOUR|CP30|SUBA|ALTO|AAT3|GOLF|R200|FAET|GP3|TEXA|LXR|B209|D250|GY80|P149|GA7|TRDO|FB1A|T51'), ('c172', 'TWEN'), ('c150', 'C42|SKRA|G3|FK9|FK14|TL30|JABI|JAB2|SYMP|NNJA|ASTO|ALGR|JUNR|PELI|DV1|ESCP'), ('t34', 'PC21|E314|G12T|TB30|G120|CT4'), ('glider', 'DIMO|SF25|G109|RF10|RF5|RF6|L13M'), ('crj9', 'AJ27'), ('atr', 'D328'), ('c130', 'AN12'), ('taildragger', 'SAVG|J1|PZ04|BUSH|MR35|CMAS'), ('biplane', 'AN2|SV4|TVL4|MA5|BIPL'), ('pitts', 'PTMS'), ('caravan', 'PC6T|P750|FBA2'), ('cropduster', 'CRES|FU24'), ('aerobat', 'YK50|YK55|Z26|EXNG'), ('tecnam', 'P212'), ('cirrus', 'DA50'), ('ercoupe', 'CUCA'),
 ('goose', 'G21T?|G44|G73T?'), ('cornell', 'PT19|FA62|PT22|PT26|RYST'), ('b429', 'B429|B427|B222|B230|B430'), ('a109', 'A109|A119'), ('b742', 'B74[12]|E4'), ('huey', 'UH1Y?|B205|B212|B214|B412'), ('s92', 'S92|H53S?|S65C|S61R?|AS32|AS3B|EC25|PUMA|NH90|EH10|MI8|MI14|MI38'), ('chinook', 'H4[67]'), ('bell47', 'B47[GJT]|KH4|UH12|H12T'), ('icon', 'A5|SREY|RC3|AVTR'), ('lake', 'LA4|LA25'),
 ('r44', 'UHEL|EXEJ|BABY|BRB2|B305|SCOR|A600|CH7|CH12|CH14|CHIF|COMU|DRAG|S330|S360|S434|S274|S278|S285|ULTS|G2CA'),
 ('cub', 'CC11|J2|AR6T|CAMP|S1|FNKB|TF19|SKYR'), ('taildragger', 'CRER|TAIL|RELI|DG15|RBEL|SSTL|RS20|SAKO'), ('c150', 'PIAT|PIVI|ECHO|GX|AP22|SVNH|BD4|CH80|VTRA'), ('rv', 'SRAI|KR2|HROC|MIMU|ONEX|CASS|VP2'), ('pa28', 'EVSS|CH65|CH2T|TL20|VL3|PULS|XL2|TAMP|TB21|ALIG|RALL|LEG2|MOR2|BDOG|AP32|ZEPH'),
 ('pitts', 'SA30|ACR2|DSA1|BLKS'), ('biplane', 'CB1|WACC'), ('bonanza', 'B14A'), ('texan', 'VALI'), ('mooney', 'MITE'), ('t34', 'TUCA|DHC1'), ('albatros', 'T33'), ('fighter', 'MRF1|A4'), ('c172', 'VO10'), ('c206', 'GA8'), ('caravan', 'DHC3'), ('baron', 'C303|PA27'), ('navajo', 'AC80|AC95'), ('king90', 'U21'), ('king350', 'SW3'), ('tbm', 'M700'), ('courier', 'SH36'), ('otter', 'BN2P'),
 ('dc3', 'DC3[ST]?|C47|LI2'), ('beech18', 'BE18|B18T'), ('mustang', 'P51|P40|SPIT|HURI|CORS|P47'), ('texan', 'T6|HARV|BT7|BT13|SNJ'), ('albatros', 'L[13]9|L159|L59|L29'), ('mu2', 'MU2'), ('avanti', 'P180'),
 ('longez', 'LGEZ|VEZE|COZY|VELO'), ('balloon', 'BALL'), ('t34', 'T28|YK52|CJ6|F260'), ('tbm', 'LNP4|EVOT|E500'), ('king350', 'BE99'), ('baron', 'BE65'), ('g100', 'WW24'), ('cirrus', 'C240|GLAS'), ('pa28', 'BE77|P208|SIRA|PISI|NG5'),
 ('biplane', 'BE17|ST75|N3N|G164|WACF|WACO|DH82|BU31|BU33'), ('pitts', 'PTS[12]|EAGL|BOLT'), ('cropduster', 'AT[34568][TP]|SS2[TP]|PA25|PA36|C188|M18T?'), ('aerobat', 'E300|E200|E230|E330|EDGE|XA41|SU26|SU29|SU31|CP10|G2T1|LASE'),
 ('skymaster', 'C33[67]|P337'), ('ercoupe', 'ERCO'), ('glider', 'A20J|A32E|A32P|A33E|A33P|A34E|ARCE|ARCP|AS14|AS16|AS20|AS21|AS22|AS24|AS25|AS26|AS28|AS29|AS30|AS31|DG1T|DG80|DISC|DUOD|GLID|GLIM|JANU|LK17|LK19|LK20|LS10|LS8|LS9|NIMB|PK20|QINT|S10S|S12|S12S|S6|TS1J|VENT|VNTE'),  # Gliders.
 ('cub', 'HIGH|L8A?|TAY[BD]|AR11|AR15|AR65|J[45]|L5|PA1[4-7]|PA20|E?FOX|AVID'), ('taildragger', 'S108|S10|O1|MUS2|FA24|BEAR|COUR'), ('c150', 'GLST|PA22|FDCT|COY2|JAB4'), ('bonanza', 'BL17|AC11|NAVI'), ('rv', 'CH60|SONX|WAIX|T18|GC1'),
 ('as350', 'AS50|AS55'), ('aw139', 'A139|A169|A189|S76'), ('tecnam', 'P06T'), ('c150', 'C15[02]|C162'), ('seminole', 'PA44|BE76|DA42|DA62'), ('navajo', 'PA31|PAY[1-4]|C4[012][1-5]|C414|C425|C441|C340|C335|AEST|BE60|AC[69]0'), ('praetor', 'E545|E550'), ('hawker', 'H25.|HA4T'), ('vision', 'SF50'), ('diamond', 'DA40|DV20'), ('rv', 'RV.*'), ('h60', 'H60|S70'), ('twinheli', 'A139|A109|A169|A189|B429|S76|S92|B212|B412|UH1|EC55|AS65'),
 ('c206', 'C82T|[PT]210'), ('taildragger', 'C19[05]'), ('caravan', 'K100'), ('bonanza', 'BT36|T36T'), ('baron', 'B58T|BE95|BE50|BE[678]0'), ('t34', 'TEX2|PC[79]'), ('tbm', 'PA46'),
 ('otter', 'DHC6|D228|L410|SC7|AN28|Y12'), ('courier', 'C408'), ('t38', 'T38|F5'), ('f15', 'F15'), ('f18', 'F18[HS]?'), ('er2', 'U2'), ('guppy', 'SGUP'), ('wb57', 'WB57'), ('t34', 'T34[PT]'), ('b733', 'B73[345]'), ('b737', 'B73[1267]|B37M|E737'), ('b738', 'B738|P8'), ('b38m', 'B38M'), ('b739', 'B739'), ('b39m', 'B39M|B3XM'), ('a319', 'A31[89]|A19N'), ('a320', 'A320|A20N|C919'), ('a321', 'A321|A21N'), ('bcs', 'BCS[13]'),
 ('e75', 'E170|E75[SL]'), ('e190', 'E19[05]|E29[05]|E275|SU95'), ('b752', 'B75[23]|T204'), ('b763', 'B76[234]'), ('b772', 'B772|B77L'), ('b77w', 'B773|B77W|B77[89]'), ('b788', 'B788'), ('b789', 'B789|B78X'),
 ('a332', 'A33[028]|A310|A30[06B]'), ('a333', 'A33[39]'), ('a359', 'A359'), ('a35k', 'A35K'), ('a346', 'A34[2356]'), ('b707', 'B70[13]|K35[RET]|C135|R135|E3TF|E3CF|E6|DC8.?'), ('b748', 'B748'), ('dreamlifter', 'BLCF'), ('beluga', 'A3ST'), ('belugaxl', 'A337'), ('b744', 'B74[1234DRS]'), ('a388', 'A388'), ('md11', 'MD11|DC10'),
 ('crj2', 'CRJ[12]'), ('crj7', 'CRJ7'), ('crj9', 'CRJ[79X]'), ('e145', 'E135|E145|E45X|E35L'), ('md80', 'MD8[1-8]|MD90|DC9.?'), ('b712', 'B712|F100|F70'), ('atr', 'AT[47][2-6]|AT4[35]|F50'), ('dh8', 'DH8[A-D]'), ('saab', 'SF34|SB20|E120|JS[34][12]|SW4'),
 ('g280', 'G280'), ('g150', 'G150'), ('g200', 'GALX|G200'), ('g100', 'ASTR'), ('g1', 'G159'), ('g2', 'GLF2'), ('g3', 'GLF3'), ('g4', 'GLF4'), ('g5', 'GLF5'), ('g650', 'GLF6|GA8C'), ('g700', 'GA7C'), ('g400', 'GA4C'), ('g500', 'GA5C'), ('g600', 'GA6C'), ('global', 'GL[5-8]T|GLEX'), ('cl60', 'CL60'), ('cl30', 'CL30|CL35|E545|E550|H25.|HA4T'), ('latitude', 'C68A|C680'), ('citation', 'C700|C750|C650'), ('xls', 'C56X|C560|C55B'),
 ('pc24', 'PC24'), ('hondajet', 'HDJT'), ('phenom', 'E50P|E55P'), ('cj', 'C25.|C5[0-2].|C55.|EA50|PRM1|MU30|BE40|SBR.'), ('lear', 'LJ..'), ('falcon', 'F2TH|FA[12]0|FA6X'), ('falcon3', 'F900|FA50|FA[578]X'),
 ('kingair', 'BE20'), ('king90', 'BE9[LT]|BE10|C90'), ('king350', 'B350|BE30|B190'), ('pc12', 'PC12'), ('tbm', 'TBM[789]|P46T|M[56]00|M700|EPIC'), ('caravan', 'C208|KODI|DHC2'),
 ('baron', 'BE5[58]|BE60|PA3[0149]|PA44|PA23|C3[1-4]0|C4[012][1-5]|C414|DA42|DA62|P68|AC[56]0|PAY[1-4]|C425|C441'),
 ('cub', 'PA1[128]|J3|CC1[189]'), ('taildragger', 'C120|C140|C170|C18[058]|BL8|HUSK|CH7.|M[4-7]'), ('c206', 'C20[5-7]|C210|C2[01]0|T206|T210|C77R|C72R|C82[RS]'), ('c172', 'C1[24578][025678]|DV20|SHRK|EV97'),
 ('vtail', 'BE35'), ('bonanza', 'BE3[36]|B36T'), ('mooney', 'M20.'), ('cirrus', 'SR2[02]|S22T|COL[34]|LC4.'), ('pa28', 'P28.|PA2[48]|PA3[28]|P32[RT]|PA46|BE2[34]|BE19|DA40|RV.*|AA[15]|TOBA|TB[2M]0|DR40|LNC.|T6|CRUZ|SLG.|C162X'),
 ('r44', 'R22|R44|R66'), ('ec35', 'EC[23]0|EC[34]5|GAZL|H120|H130|H135|H145|G2CA'), ('b407', 'B06T?|B407|B427|B47.|B505|AS50|AS55|MD52|H500|H269|EN[24]8|EXEC'), ('fighter', 'F1[68]|F18[HS]|F22A?|F35|VF35|EUFI|RFAL|MIR2|SB39|TOR|HAWK|AJET'), ('c130', 'C130|C30J'), ('c17', 'C17|C141'), ('an124', 'A124|A225'), ('c5', 'C5M?'), ('il76', 'IL76|Y20'), ('a400', 'A400'), ('kc390', 'E390|C1|KC2'), ('p3', 'P3|L188')]
HELI = {'helicopter', 'gazelle', 'dauphin', 's61', 'puma', 'blackhawk'}
types = {}
for t in sorted(set(tar) | set('''SHIP DRON JAS4 M700 DH3T C310 C320 ULAC TRIK PARA H64 A129 TIGR V22 B25 A10 B721 B722 B461 B462 B463 RJ1H RJ85 RJ70 C295 CN35 C27J AN32 AN26 AN24 C212 B52 WT9 G115 A210 EUPA PNR2 PNR3 D11 Z42 Z43 BR23 BREZ DR10 MCR1 MCR4 AURA SD4 DR30 HR20 D140 TOUR CP30 SUBA ALTO AAT3 GOLF R200 FAET GP3 TEXA LXR B209 D250 GY80 P149 GA7 TRDO FB1A T51 TWEN C42 SKRA G3 FK9 FK14 TL30 JABI JAB2 SYMP NNJA ASTO ALGR JUNR PELI DV1 ESCP PC21 E314 G12T TB30 G120 CT4 DIMO SF25 G109 RF10 RF5 RF6 L13M AJ27 D328 AN12 SAVG J1 PZ04 BUSH MR35 CMAS AN2 SV4 TVL4 MA5 BIPL PTMS PC6T P750 FBA2 CRES FU24 YK50 YK55 Z26 EXNG P212 DA50 CUCA'''.split()) | {'E4', 'CC11', 'SSTL', 'P28A', 'P28R', 'P28B', 'P28T', 'P32R', 'PA28', 'K35R', 'K35E', 'C135', 'R135', 'E6', 'C919', 'BLCF', 'GA4C', 'A337', 'K100', 'T36T', 'H25B', 'S70'}):
    hit = next((s for s, r in RULES if re.fullmatch(r, t)), None) or ('twinheli' if tar.get(t) in HELI else 'gyro' if tar.get(t) == 'gyrocopter' else None)
    if hit: types.setdefault(hit, []).append(t)

# Paint that no airline flies: makers' own, and single aircraft. Nothing is looked up by its name.
HOUSES = {m for m, _ in MAKERS} | {v if isinstance(v, str) else v[0] for v in TAILS.values()} | {'NASA'}

# How the registry names who an aircraft is painted for.
NAMES = {'delta connection': 'DAL', 'delta air lines': 'DAL', 'american eagle': 'AAL', 'united express': 'UAL', 'federal express': 'FDX', 'united parcel service': 'UPS', 'amazon': 'PRIME', '=prime air': 'PRIME', 'alaska airlines': 'ASA', 'hawaiian airlines': 'HAL', 'air canada express': 'ACA', 'westjet encore': 'WJA', 'klm cityhopper': 'KLM', 'lufthansa cityline': 'DLH',
         'ba cityflyer': 'BAW', 'hop!': 'AFR', 'iberia express': 'IBE', 'qantaslink': 'QFA', 'latam': 'LAN', 'tam linhas': 'LAN', 'aeromexico connect': 'AMX', 'china cargo': 'CES', 'tui fly': 'TOM', 'wizz air': 'WZZ', 'dhl': 'BCS', 'united states coast guard': 'USCG', 'us coast guard': 'USCG',
         '=atlas air': 'GTI', 'atlas air inc': 'GTI', 'atlas air llc': 'GTI', 'allegiant air llc': 'AAY', 'kalitta air llc': 'CKS', 'omni air international': 'OAE', 'delta air transport heritage': 'DAL', 'swiss international': 'SWR', 'all nippon': 'ANA', 'jetblue': 'JBU', 'southwest airlines': 'SWA'}
NAMES.update({'national aeronautics': 'NASA', 'nasa ': 'NASA', 'nasa/': 'NASA'})
NAMES.update({'aeko kula': 'AAH', 'maersk air cargo': 'SRR', 'air china cargo': 'CCA', 'delux public charter': 'JSX', 'breeze aviation group': 'MXY', 'jazz aviation': 'ACA'})
for n, k in FLEET_NAMES.items(): NAMES[n] = k
for k, v in A.items():
    if k in HOUSES: continue
    n = v['name'].lower()
    if k in ('PLAIN', 'GREY') or not n: continue
    if ' ' in n and len(n) > 6: NAMES.setdefault(n, k)
    else:  # "American Leasing" and the "American Airpower Museum" aren't American Airlines. A name ending in " air" matches any word that starts so.
        for e in (n, n + ' air'): NAMES.setdefault('=' + e, k)
        for e in (' airlines', ' airline', ' airways', ' air lines'): NAMES.setdefault(n + e, k)
for n in [n for n in NAMES if n.endswith(' air') and n[0] != '=']:
    k = NAMES.pop(n)
    NAMES.setdefault('=' + n, k)
    for e in (' lines', ' cargo', ' co') + ((' inc', ' llc') if k in ('CKS', 'GTI', 'OAE', 'KAP', 'PRIME', 'ABX') else ()): NAMES.setdefault(n + e, k)
MILITARY = ['air force', 'navy', 'marine corps', 'army', 'national guard', 'luftwaffe', 'nato']

def short(o):
    """Paths written as briefly as possible: M0.370 0.620 becomes M.37 .62."""
    if isinstance(o, dict): return {k: short(v) for k, v in o.items()}
    if isinstance(o, (list, tuple)): return [short(v) for v in o]
    if not isinstance(o, str) or not re.match(r'M ?-?[\d.]', o): return o
    def number(m):
        v = m[0]
        if '.' in v: v = v.rstrip('0').rstrip('.')
        v = re.sub(r'^(-?)0+(?=[.\d])', r'\1', v)
        return '0' if v in ('', '-', '-0') else v
    return re.sub(r' *([A-Z]) *', r' \1', re.sub(r'-?(?:\d+\.?\d*|\.\d+)', number, o)).strip()
clean = lambda o: json.dumps(short(o), separators=(',', ':'), ensure_ascii=False)
L = []
for s, ts in types.items(): L.append('T %s %s' % (s, ' '.join(ts)))
for k, v in A.items():
    if k in ('PLAIN', 'GREY', 'USCG', 'PRIME') or k in HOUSES: continue
    L.append('C %s %s %s' % (k, k, v['iata'] or '-'))
    for a in v['also']: L.append('C %s %s %s' % (a, k, OWN.get(a, v['iata']) or '-'))
# Fly for several airlines: the registry says whose paint, and for the first two also whose flight number.
L += ['C SKW ? -', 'C RPA ? -']
L += ['L ' + c for c in ('GTI', 'ATN', 'ABX', 'SCX', 'HAL', 'ASA')]
for n, k in sorted(NAMES.items(), key=lambda x: -len(x[0])): L.append('N %s %s' % (k, n))
L += ['M ' + m for m in MILITARY]
L += ['P ' + ' '.join([*PRIVATE, *nasa.SHAPES, 'fighter']), 'F ' + ' '.join([*FLEETS, 'VJA', 'KAP', 'NASA'])]
L += ['R %s %s' % (t, v if isinstance(v, str) else ' '.join(v)) for t, v in TAILS.items()]
L += ['R %s %s' % (t, k) for t, k in regional.TAILS.items() if t not in TAILS]
L += ['H %s %s' % m for m in MAKERS]
shapes = {k: f() for k, f in [*SHAPES.items(), *PRIVATE.items(), *JUMBOS.items(), *nasa.SHAPES.items()]}
for k, s in shapes.items(): L.append('S %s %s' % (k, clean({a: ([round(x, 1) for x in b] if isinstance(b, (list, tuple)) and a != 'steps' else [[round(x, 1) if isinstance(x, float) else x for x in t] for t in b] if a == 'steps' else b) for a, b in s.items()})))
import gear
for k, g in gear.lines(shapes, SHAPES): L.append('G %s %s' % (k, clean(g)))
for k, v in A.items(): L.append('A %s %s' % (k, clean({a: b for a, b in v.items() if a not in ('also', 'name') and b is not None})))
assert not {s for s in types if s not in shapes}, 'no such shape'
assert not HOUSES - set(A), 'no such paint'
assert not set(NAMES.values()) - set(A), 'a name for a paint that is not there: frames would refuse the file'
seen = set()
for l in L:
    if l[0] == 'C': c = l.split()[1]; assert c not in seen, 'twice: ' + c; seen.add(c)
import above, rockets, spacecraft, places, tables, ship_fleet, ship_calls, ship_plans, trains, landscapes, airside, tracks, metros
L += rockets.lines() + spacecraft.lines(rockets.ROCKETS) + places.lines(rockets.ROCKETS) + tables.lines() + ship_calls.lines() + ship_plans.lines() + ship_fleet.lines() + trains.lines() + landscapes.lines() + airside.lines() + tracks.lines() + metros.lines()
L = above.LINES + L  # First, so that the app can read its own without reading the rest.
bare = sorted({t for v in types.values() for t in v} - set(above.seen))
print('No view from above, so drawn as a plain silhouette in its paint:', ' '.join(bare))
for k, v in A.items():
    for c in [x for y in v.get('top', {}).values() for x in ([y] if isinstance(y, str) else y)]: assert re.fullmatch('#[0-9a-f]{6}', c), 'odd color in the top of ' + k
# The first line numbers the file: today and a count, raised only when something changed. Frames take the higher number.
out = os.path.join(assets, 'liveries.txt'); before = open(out, encoding='utf-8').read().split('\n', 1) if os.path.exists(out) else ['', '']
had = int(before[0][4:]) if before[0].startswith('V 1 ') else 0
number = had if before[1] == '\n'.join(L) + '\n' else max(had + 1, int(datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%d')) * 100 + 1)
with open(out, 'w', encoding='utf-8', newline='\n') as f: f.write('V 1 %d\n' % number + '\n'.join(L) + '\n')
print('%d liveries, %d airline codes, %d shapes for %d types, %d KB' % (len(A) - 3, len(seen), len(shapes), sum(map(len, types.values())), os.path.getsize(os.path.join(assets, 'liveries.txt')) // 1024))
if len(sys.argv) > 1:
    from preview import sheet
    sheet([(k + ' ' + v['name'], shapes['c130' if k == 'USCG' else 'a320'], v) for k, v in A.items()][:48], sys.argv[1], row=165)
