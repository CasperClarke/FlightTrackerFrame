"""Which ship is of which class, and what makes her different: MMSI, name, line, year, length and beam in meters."""
from ships import *
from ship_kit import *
import ships, ship_royal as r, ship_carnival as c, ship_msc as m, ship_ncl as n

# Class: side, from above, length, beam.
CLASSES = {
    'plain': (plain, plain_top, 290, 34), 'icon': (lambda: icon(None), icon_top, 365, 49), 'oasis': (r.oasis, r.oasis_top, 362, 47), 'wonder': (lambda: r.oasis(True), lambda: r.oasis_top(True), 362, 47),
    'quantum': (r.quantum, r.quantum_top, 348, 41), 'odyssey': (lambda: r.quantum(True, True), lambda: r.quantum_top(True, True), 348, 41),
    'freedom': (lambda: r.voyager(True), lambda: r.voyager_top(True), 339, 39), 'voyager': (r.voyager, r.voyager_top, 311, 38), 'mariner': (r.voyager, lambda: r.voyager_top(True), 311, 38), 'radiance': (r.radiance, r.radiance_top, 293, 32), 'vision': (r.vision, r.vision_top, 279, 32),
    'excel': (lambda: excel(None), excel_top, 345, 42), 'vista': (lambda: c.dream('vista'), lambda: c.dream_top('vista'), 323, 37), 'venezia': (lambda: c.dream('venezia'), lambda: c.dream_top('venezia'), 323, 37), 'firenze': (lambda: c.dream('venezia'), lambda: c.dream_top('firenze'), 323, 37), 'dream': (c.dream, c.dream_top, 306, 37),
    'splendor': (lambda: c.conquest('splendor'), lambda: c.conquest_top('splendor'), 290, 36), 'conquest': (c.conquest, c.conquest_top, 291, 35), 'newtail': (lambda: c.conquest('newtail'), c.conquest_top, 291, 35), 'sunshine': (lambda: c.conquest('sunshine'), lambda: c.conquest_top('sunshine'), 272, 35),
    'spirit': (c.spirit, c.spirit_top, 293, 32), 'luminosa': (lambda: c.spirit(True), lambda: c.spirit_top(True), 294, 32), 'grand': (c.grand, c.grand_top, 290, 36), 'fantasy': (c.fantasy, c.fantasy_top, 261, 31),
    'world': (m.world, m.world_top, 333, 47), 'grandiosa': (lambda: m.meraviglia(True), lambda: m.meraviglia_top(True), 331, 43), 'meraviglia': (m.meraviglia, m.meraviglia_top, 316, 43), 'seashore': (lambda: m.seaside(True), lambda: m.seaside_top(True), 339, 41),
    'seaside': (m.seaside, m.seaside_top, 323, 41), 'fantasia': (m.fantasia, m.fantasia_top, 333, 38), 'musica': (m.musica, m.musica_top, 294, 32), 'lirica': (m.lirica, m.lirica_top, 275, 29),
    'aqua': (lambda: n.prima(True), lambda: n.prima_top(True), 322, 41), 'prima': (n.prima, n.prima_top, 294, 41), 'escape': (lambda: n.breakaway(True), n.breakaway_top, 326, 41), 'bliss': (lambda: n.breakaway(True, True), lambda: n.breakaway_top(True), 333, 41), 'breakaway': (n.breakaway, n.breakaway_top, 326, 40),
    'epic': (n.epic, n.epic_top, 329, 41), 'jewel': (lambda: n.older('jewel'), lambda: n.older_top('jewel'), 294, 32), 'dawn': (lambda: n.older('dawn'), lambda: n.older_top('dawn'), 294, 32), 'sun': (lambda: n.older('sun'), lambda: n.older_top('sun'), 258, 32),
    'hawaii': (n.hawaii, n.hawaii_top, 281, 32), 'leo': (n.leo, n.leo_top, 269, 32), 'lady': (lambda: lady(None), lady_top, 278, 38),
}
bow = {'newtail': (84, 68, 47), 'vista': (70, 62, 47), 'dream': (70, 62, 47), 'venezia': (70, 62, 47), 'firenze': (70, 62, 47), 'splendor': (84, 68, 47), 'conquest': (84, 68, 47), 'sunshine': (84, 68, 47), 'spirit': (66, 64, 48), 'luminosa': (66, 64, 48), 'grand': (88, 70, 54), 'fantasy': (66, 82, 66)}
ROYAL = '''311001178 Icon icon 2024|311001551 Star icon 2025|311001716 Legend icon 2026|311020600 Oasis oasis 2009|311020700 Allure oasis 2010|311000396 Harmony oasis 2016|311000660 Symphony oasis 2018|311001033 Wonder wonder 2022|311001259 Utopia wonder 2024
311000267 Quantum quantum 2014|311000274 Anthem quantum 2015|311000397 Ovation quantum 2016|210563000 Spectrum odyssey 2019|311000912 Odyssey odyssey 2021|309906000 Freedom freedom 2006|309436000 Liberty freedom 2007|309374000 Independence freedom 2008
311317000 Voyager mariner 1999|311316728,311316000 Explorer voyager 2000|311263000 Adventure mariner 2001|311478000 Navigator mariner 2002|311493000 Mariner mariner 2003|311319000 Radiance radiance 2001|311361000 Brilliance radiance 2002|311492000 Serenade radiance 2003|311583000 Jewel radiance 2004
311315000 Grandeur vision 1996|311805000 Rhapsody vision 1997|311733000 Enchantment vision 1997|311321000 Vision vision 1998'''
CARNIVAL = '''311001049 Mardi Gras excel 2021|311001223 Celebration excel 2022|311001390 Jubilee excel 2023|356883000 Vista vista 2016|370039000 Horizon vista 2018|374527000 Panorama vista 2019|311001253 Venezia venezia 2019|352003546 Firenze firenze 2020
370490000 Dream dream 2009|370491000 Magic dream 2011|354842000 Breeze dream 2012|372808000 Splendor splendor 2008|357657000 Conquest conquest 2002|357659000 Glory conquest 2003|354298000 Valor conquest 2004|371083000 Liberty conquest 2005|371154000 Freedom newtail 2007
308017000 Sunshine sunshine 1996|308045000 Sunrise sunshine 1999|355263000 Radiance sunshine 2000|311001095 Spirit spirit 2001|354215000 Pride spirit 2001|311001094 Legend spirit 2002|354277000 Miracle spirit 2004|311001201 Luminosa luminosa 2009
311001595 Adventure grand 2001|311001596 Encounter grand 2002|355831000 Elation fantasy 1998|355833000 Paradise fantasy 1998'''
MSCS = '''256070000 World Europa world 2022|249193000 World America world 2025|248156000 World Asia world 2026|215325000 Grandiosa grandiosa 2019|215610000 Virtuosa grandiosa 2021|256281000 Euribia grandiosa 2023|249973000 Meraviglia meraviglia 2017|248992000 Bellissima meraviglia 2019
215920000 Seashore seashore 2021|256059000 Seascape seashore 2022|248392000 Seaside seaside 2017|248717000 Seaview seaside 2018|370648000 Fantasia fantasia 2008|357698000 Splendida fantasia 2009|373178000 Divina fantasia 2012|371861000 Preziosa fantasia 2013
352003000 Musica musica 2006|372497000 Orchestra musica 2007|355931000 Poesia musica 2008|352594000 Magnifica musica 2010|356042000 Lirica lirica 2003|357627000 Opera lirica 2004|357281000 Armonia lirica 2001|356716000 Sinfonia lirica 2002'''
NCLS = '''311001781 Luna aqua 2026|311001559 Aqua aqua 2025|311001127 Viva prima 2023|311001059 Prima prima 2022|311000879 Encore bliss 2019|311000710 Bliss bliss 2018|311000599 Joy bliss 2017|311000341 Escape escape 2015|311050900 Getaway breakaway 2014|311050800 Breakaway breakaway 2013
311018500 Epic epic 2010|309951000 Gem jewel 2007|309653000 Pearl jewel 2006|308416000 Jade jewel 2006|311827000 Jewel jewel 2005|366994450 Pride_of_America hawaii 2005|311307000 Dawn dawn 2002|311082000 Star dawn 2001|311109000 Sun sun 2001|311746000 Spirit leo 1998'''
LADIES = '311000807 Scarlet lady 2021|311000983 Valiant lady 2022|311001056 Resilient lady 2023|311001167 Brilliant lady 2025'
def rows(s):
    for e in s.replace('\n', '|').split('|'):
        f = e.split(' '); yield f[0], ' '.join(f[1:-2]).replace('_', ' '), f[-2], f[-1]
ART = {'Luna': n.art_luna, 'Aqua': n.art_aqua, 'Viva': lambda: n.art_prima(True), 'Prima': n.art_prima, 'Encore': n.art_encore, 'Bliss': n.art_bliss, 'Joy': n.art_joy, 'Escape': n.art_escape, 'Getaway': n.art_getaway, 'Breakaway': n.art_breakaway,
       'Epic': n.art_epic, 'Gem': n.art_gem, 'Pearl': n.art_pearl, 'Jade': n.art_jade, 'Jewel': n.art_jewel, 'Pride of America': n.art_america, 'Dawn': n.art_dawn, 'Star': n.art_star, 'Sun': n.art_sun, 'Spirit': n.art_spirit}
def euribia():
    o = []
    for i in range(14): x = 40 + i * 58; o += [n.ribbon(('#1f7f9f', '#3fb0b8', '#2f5fae', '#6fcfc4')[i % 4], (x, 4, 1), (x + 30, 24 - i % 3 * 5, 5), (x + 70, 12, 4), (min(860, x + 100), 4, .8)), F('#e8f6f8', 1.2, (x + 10, 8), (x + 34, 22 - i % 3 * 5), (x + 60, 14))]
    return [['clip', path(hull(74, 46, 41, 60, 400)[0])]] + o + [['unclip']]
FAIRLY = dict(quantum=(152, .5, 27), oasis=(156, .44, 27), freedom=(150, .42, 34), voyager=(150, .36, 40), mariner=(150, .36, 40))
def fleet():
    """MMSIs, name, line, class, year, own paint."""
    for i, a, k, y in rows(ROYAL):
        new = k in ('wonder', 'odyssey', 'icon')
        paint = icon_name(a) if k == 'icon' else r.big(a) if new else r.big(a, FAIRLY[k][0], FAIRLY[k][1], FAIRLY[k][2]) if k in FAIRLY else r.small(a + ' of the Seas')
        if a in ('Quantum', 'Anthem', 'Ovation'): paint += r.beast(a)
        if a in ('Voyager', 'Mariner', 'Adventure'): paint += slidetower(792, 146, 28, ('#e2b02a', '#2f7fc4') if a != 'Adventure' else ('#4f9f5c', '#7fc4d9'), .8, 1)
        if a == 'Navigator': paint += [S('#cdd6db', 1.4, (x, 131), (x, u)) for x, u in ((850, 150), (872, 145), (894, 140))] + slidetower(836, 131, 30, ('#2f7fc4', '#6fc4e0'), 1, 1)
        if k == 'oasis' or a in ('Wonder', 'Utopia'): paint += r.storm(*(('#e2b02a', '#4f9f5c', '#2f7fc4') if a != 'Utopia' else ('#7a3f98', '#2f7fc4', '#e4572e')))
        yield i, a + ' of the Seas', 'Royal Caribbean', k, y, [SPLIT] + paint
    for i, a, k, y in rows(CARNIVAL):
        full, kk = a if a == 'Mardi Gras' else 'Carnival ' + a, 'conquest' if k == 'newtail' else k
        under = [] if k == 'excel' or a == 'Adventure' else c.bluebow(*bow[kk], lines=('#e9b52e', '#e9b52e')) if k in ('venezia', 'firenze') else c.bluebow(*bow[kk])
        paint = [fit(866, 17, 12, 82, '#1f2c52', a, 1)] if k == 'excel' else []
        if k == 'excel': paint += [text(56, 42, 10, '#e9b52e', 'Mardi Gras', 1)] if a == full else c.label(full, 52, 40, room=74)
        elif a == 'Adventure': paint += c.label(full, 104, 42, '#22325c') + c.carnivallogo(796, 6, .8)
        else: paint += c.label(full, 64 if k == 'grand' else 50, 34)
        if kk in ('dream', 'conquest', 'splendor', 'sunshine'): paint += [fit(704, 128, 8.6, 92, '#22325c', full, 1)] if k == 'dream' else c.sidename(full, 392, 75, 9.4)
        if k == 'spirit': paint += slidetower(800, 142, 32, ('#2f9f86', '#58a83c', '#8cc152'), 1.1, 1)
        if k in ('venezia', 'firenze'): paint += c.costafunnel(a == 'Firenze') + [text(796, 13, 17, '#22325c', 'Carnival', 1), text(797, 5.6, 6, '#22325c', 'Fun Italian Style', 1)]
        if a == 'Encounter': paint += c.carnivallogo(796, 6, .8) + [R('#b3202c', 470, 975, 0, 2.6)]
        if a in ('Legend', 'Magic', 'Freedom', 'Jubilee'): paint += c.crest(118 if k != 'newtail' else 122, 18, star=a == 'Jubilee')
        yield i, full, 'Carnival', k, y, under + [SPLIT] + paint
    for i, a, k, y in rows(MSCS): yield i, 'MSC ' + a, 'MSC', k, y, (euribia() if a == 'Euribia' else []) + [SPLIT] + (m.name('MSC ' + a) if k != 'world' else m.name('MSC ' + a, 80, 40))
    for i, a, k, y in rows(NCLS): yield i, a if a == 'Pride of America' else 'Norwegian ' + a, 'Norwegian', k, y, n.dressed(k, ART[a]())
    for i, a, k, y in rows(LADIES): yield i, a + ' Lady', 'Virgin', k, y, [SPLIT] + lady_paint(a)

def lines():
    """W: a class, with 'own' where the ship's paint goes. B: a ship. D: a port."""
    import json; js = lambda v: json.dumps(v, separators=(',', ':'), ensure_ascii=True)
    from ship_ports import ports as harbors
    whole = lambda s: [[int(v) if isinstance(v, float) and v == int(v) else v for v in q] for q in flat(s)]
    # On the blue bows portholes get a pale frame, or they can hardly be seen.
    blue = lambda o: [t for s in flat(o) for t in (framed(s, '#b9c6d6', .5) if s[0] == 'win' and s[3] > SKY - 66 and s[1] < 430 and s[5] < 7.5 else [s])]
    side = lambda k, a: whole(blue(a())) if k in bow or k == 'excel' else whole(a())
    out = ['W' + k + '\t%d\t%d\t' % (l, b) + js(side(k, a)) + '\t' + js(whole(t())) for k, (a, t, l, b) in CLASSES.items()]
    out += ['\t'.join(('B' + i, a, l, k, y, js(whole(own)))) for i, a, l, k, y, own in fleet()]
    return out + ['\t'.join(['D' + p[0]] + p[1:]) for p in harbors()]
