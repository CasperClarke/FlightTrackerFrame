"""Which ship is of which class, and what makes her different: MMSI, name, line, year, length and beam in meters."""
from ships import *
from ship_kit import *
import ships, ship_royal as r, ship_carnival as c, ship_msc as m, ship_ncl as n, ship_more as x, ship_lines as l, ship_fine as f, ship_lux as u, ship_euro as e, ship_small as z, ship_rest as t
from ship_boats import BOATS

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
    'enchantment': (x.enchantment, x.enchantment_top, 302, 32), 'fortuna': (lambda: c.conquest('fortuna'), lambda: c.conquest_top('fortuna'), 272, 35), 'atlantica': (lambda: c.spirit(True, True), lambda: c.spirit_top(True, True), 293, 32), 'classica': (x.paradise, x.paradise_top, 220, 31),
    'magic': (lambda: x.disney('magic'), lambda: x.disney_top('magic'), 300, 32), 'dwonder': (lambda: x.disney('wonder'), lambda: x.disney_top('wonder'), 300, 32), 'dreamer': (x.disney, x.disney_top, 340, 37), 'wish': (lambda: x.disney('wish'), lambda: x.disney_top('wish'), 341, 39),
    'edge': (lambda: l.tall(l.edge(), 1.069), lambda: l.celebrity_top('edge'), 306, 39), 'beyond': (l.edge, lambda: l.celebrity_top('edge'), 327, 39), 'solstice': (l.solstice, lambda: l.celebrity_top('solstice'), 317, 37), 'reflection': (lambda: l.solstice('reflection'), lambda: l.celebrity_top('reflection'), 319, 37), 'millennium': (l.millennium, lambda: l.celebrity_top('millennium'), 294, 32),
    'sphere': (l.sphere, lambda: l.princess_top('sphere'), 345, 39), 'royalp': (l.royalp, lambda: l.princess_top('royal'), 330, 38), 'coral': (l.coral, lambda: l.princess_top('coral'), 294, 32), **{k: (lambda k=k: l.grandp(k), lambda k=k: l.princess_top(k), a, b) for k, a, b in (('grandp', 290, 36), ('ruby', 289, 36), ('caribbean', 290, 36), ('diamond', 288, 38))},
    'qm2': (f.qm2, lambda: f.fine_top('qm2'), 345, 41), 'queen': (f.queen, lambda: f.fine_top('queen'), 294, 32), 'anne': (f.anne, lambda: f.fine_top('anne'), 323, 36), 'viking': (f.viking, lambda: f.fine_top('viking'), 228, 29),
    'ovista': (f.ovista, lambda: f.fine_top('ovista'), 241, 32), 'omarina': (f.omarina, lambda: f.fine_top('omarina'), 239, 32), 'regatta': (f.regatta, lambda: l.hal_top('rclass'), 181, 25), 'azamara': (f.azamara, lambda: l.hal_top('rclass'), 181, 25), 'regent': (f.regent, lambda: f.fine_top('regent'), 224, 31),
    'explora': (u.explora, lambda: u.lux_top('explora'), 249, 32), 'explora3': (u.explora, lambda: u.lux_top('explora'), 268, 32), 'luminara': (u.luminara, lambda: u.lux_top('luminara'), 242, 29), 'evrima': (u.evrima, lambda: u.lux_top('evrima'), 190, 24), 'fourseasons': (u.fourseasons, lambda: u.lux_top('fourseasons'), 207, 27),
    'nova': (u.nova, lambda: u.lux_top('nova'), 244, 30), 'moon': (u.moon, lambda: u.lux_top('moon'), 213, 27), 'encore': (u.seabourn, lambda: u.lux_top('encore'), 211, 28), 'quest': (lambda: u.seabourn(False), lambda: u.lux_top('quest'), 198, 26), 'sevenseas': (u.mariner, lambda: u.lux_top('mariner'), 216, 29),
    'serenity': (u.crystal, lambda: u.lux_top('serenity'), 250, 32), 'symphony': (lambda: u.crystal(False), lambda: u.lux_top('symphony'), 238, 30),
    'iona': (lambda: e.xl('iona'), lambda: e.xl_top('iona'), 344, 42), 'costaxl': (lambda: e.xl('costa'), lambda: e.xl_top('costa'), 337, 42), 'aidaxl': (lambda: e.xl('aida'), lambda: e.xl_top('aida'), 337, 42), 'sphinx': (e.sphinx, lambda: e.aida_top('sphinx'), 252, 32), 'aidaprima': (e.prima, lambda: e.aida_top('prima'), 300, 38),
    'meinschiff': (e.meinschiff, e.mein_top, 295, 36), 'meinlong': (e.meinschiff, e.mein_top, 316, 36), 'britannia': (e.britannia, e.britannia_top, 330, 38), 'concordia': (e.concordia, e.concordia_top, 290, 36),
    **{k: (f_, lambda k=k: z.small_top(k), a, b) for k, f_, a, b in (('windsurf', z.windsurf, 187, 20), ('starpride', z.starpride, 159, 19), ('octantis', z.octantis, 205, 23), ('mississippi', z.mississippi, 144, 23), ('american', z.american, 105, 18), ('silverspirit', z.silverspirit, 211, 27), ('shadow', z.shadow, 186, 25), ('prestige', z.prestige, 257, 33), ('windstar', z.windstar, 134, 16), ('ponant', z.ponant, 131, 18), ('emerald', z.emerald, 110, 16), ('seadream', z.seadream, 105, 15))},
    'deliziosa': (lambda: c.spirit(True, deli=True), lambda: c.spirit_top(True, deli=True), 294, 32), 'starflyer': (z.starflyer, lambda: z.small_top('starflyer'), 115, 15), 'marella': (lambda: r.vision(True), lambda: r.vision_top(True), 264, 32), 'royalclipper': (z.royalclipper, lambda: z.small_top('royalclipper'), 134, 16), 'clubmed': (lambda: z.windsurf(True), lambda: z.small_top('windsurf'), 187, 20),
    'adventure': (t.adventure, t.adventure_top, 342, 46), 'relax': (t.relax, t.relax_top, 333, 42), 'aurora': (t.aurora, lambda: t.pando_top('aurora'), 270, 32), 'arcadia': (t.arcadia, lambda: t.pando_top('arcadia'), 285, 32), 'venture': (t.venture, t.venture_top, 170, 24),
    **{k: (f_, lambda k=k: t.rest_top(k), a, b) for k, f_, a, b in (('endeavour', t.endeavour, 164, 23), ('cloud', t.cloud, 157, 21), ('wind', lambda: t.cloud(True), 157, 21), ('flora', t.flora, 101, 16), ('origin', t.origin, 101, 16))},
    'azura': (t.azura, t.azura_top, 290, 36), 'ventura': (lambda: t.azura('ventura'), lambda: t.azura_top('ventura'), 289, 36), 'diadema': (t.diadema, lambda: c.dream_top('diadema'), 306, 37), 'navigator': (t.navigator, lambda: t.rest_top('navigator'), 171, 25),
    'europa': (t.europa, lambda: t.rest_top('europa'), 199, 24), 'europa2': (lambda: t.europa(True), lambda: t.rest_top('europa2'), 225, 27), 'hanseatic': (t.hanseatic, lambda: t.rest_top('hanseatic'), 139, 22),
    'pinnacle': (l.pinnacle, lambda: l.hal_top('pinnacle'), 299, 35), 'signature': (l.vistad, lambda: l.hal_top('vista'), 285, 32), 'zuider': (lambda: l.vistad(False), lambda: l.hal_top('vista'), 285, 32), 'rclass': (l.rclass, lambda: l.hal_top('rclass'), 238, 32),
}
bow = {'newtail': (84, 68, 47), 'vista': (70, 62, 47), 'dream': (70, 62, 47), 'venezia': (70, 62, 47), 'firenze': (70, 62, 47), 'splendor': (84, 68, 47), 'conquest': (84, 68, 47), 'sunshine': (84, 68, 47), 'spirit': (66, 64, 48), 'luminosa': (66, 64, 48), 'grand': (88, 70, 54), 'fantasy': (66, 82, 66)}
ROYAL = '''311001178 Icon icon 2024|311001551 Star icon 2025|311001716 Legend icon 2026|311020600 Oasis oasis 2009|311020700 Allure oasis 2010|311000396 Harmony oasis 2016|311000660 Symphony oasis 2018|311001033 Wonder wonder 2022|311001259 Utopia wonder 2024
311000267 Quantum quantum 2014|311000274 Anthem quantum 2015|311000397 Ovation quantum 2016|210563000 Spectrum odyssey 2019|311000912 Odyssey odyssey 2021|309906000 Freedom freedom 2006|309436000 Liberty freedom 2007|309374000 Independence freedom 2008
311317000 Voyager mariner 1999|311316728,311316000 Explorer voyager 2000|311263000 Adventure mariner 2001|311478000 Navigator mariner 2002|311493000 Mariner mariner 2003|311319000 Radiance radiance 2001|311361000 Brilliance radiance 2002|311492000 Serenade radiance 2003|311583000 Jewel radiance 2004
311315000 Grandeur vision 1996|311805000 Rhapsody vision 1997|311733000 Enchantment enchantment 1997|311321000 Vision vision 1998'''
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
DISNEY = '308516000 Magic magic 1998|308457000 Wonder dwonder 1999|311042900 Dream dreamer 2011|311058700 Fantasy dreamer 2012|311001098 Wish wish 2022|311001221 Treasure wish 2024|311001540 Destiny wish 2025'
MARGARITA = '311000969 Paradise classica 1991|311002250,255916173 Beachcomber fortuna 2003|311001063 Islander atlantica 2000'
CELEBRITY = '''248325000 Edge edge 2018|215105000 Apex edge 2020|215808000 Beyond beyond 2022|256191000 Ascent beyond 2023|249457000 Xcel beyond 2025|249409000 Solstice solstice 2008|249667000 Equinox solstice 2009|249666000 Eclipse solstice 2010|248939000 Silhouette reflection 2011|229074000 Reflection reflection 2012
249055000 Millennium millennium 2000|249048000 Infinity millennium 2001|249046000 Constellation millennium 2002|249047000 Summit millennium 2001'''
PRINCESS = '''310841000 Sun sphere 2024|310869000 Star sphere 2025|310661000 Royal royalp 2013|310674000 Regal royalp 2014|310865000 Majestic royalp 2017|310780000 Sky royalp 2019|310791000 Enchanted royalp 2020|310812000 Discovery royalp 2022
310327000 Grand grandp 1998|310423000 Caribbean caribbean 2004|310500000 Crown ruby 2006|310531000 Emerald ruby 2007|310567000 Ruby ruby 2008|310866000 Diamond diamond 2004|310867000 Sapphire diamond 2004|310376000 Coral coral 2003|310384000 Island coral 2003'''
HOLLAND = '''244830547 Koningsdam pinnacle 2016|244140580 Nieuw_Statendam pinnacle 2018|245464000 Rotterdam pinnacle 2021|245206000 Eurodam signature 2008|246648000 Nieuw_Amsterdam signature 2010|245304000 Zuiderdam zuider 2002|245417000 Oosterdam zuider 2003|244128000 Westerdam zuider 2004|246028000 Noordam zuider 2006|245968000 Volendam rclass 1999|246442000 Zaandam rclass 2000'''
CUNARD = '310627000 Queen_Mary_2 qm2 2004|310625000 Queen_Elizabeth queen 2010|310624000 Queen_Victoria queen 2007|310835000 Queen_Anne anne 2024'
VIKING = '''257903000 Star viking 2015|258215000 Sea viking 2016|259186000 Sky viking 2017|257034130 Orion viking 2018|257058920 Jupiter viking 2019|258234000 Yidun viking 2017|257552000 Venus viking 2021|257800000 Mars viking 2022|257850000 Neptune viking 2022
258024000 Saturn viking 2023|257526000 Vela viking 2024|257944000 Vesta viking 2025|259269000 Mira viking 2026|257434240,247615400 Libra viking 2026'''
OCEANIA = '538009952 Vista ovista 2023|538011254 Allura ovista 2025|538003668 Marina omarina 2011|538004353 Riviera omarina 2012|538001663 Insignia regatta 1998|538001664 Regatta regatta 1998|538001665 Nautica regatta 2000|538006842 Sirena regatta 1999'
AZAMARA = '538012045 Journey azamara 2000|538012044,256216000 Quest azamara 2000|538012043 Pursuit azamara 2001|538012042 Onward azamara 1999'
REGENT = '538006712 Explorer regent 2016|538007673 Splendor regent 2020|538010706 Grandeur regent 2023'
EXPLORA = '256389000 I explora 2023|256798000 II explora 2024|248098000 III explora3 2026'
RITZ = '215001000 Evrima evrima 2022|256343000 Ilma luminara 2024|249161000 Luminara luminara 2025'
SILVERSEA = '311001189 Nova nova 2023|311001496 Ray nova 2024|311000637 Muse moon 2017|311000719 Moon moon 2020|311001044 Dawn moon 2021'
SEABOURN = '311000464 Encore encore 2016|311000585 Ovation encore 2018|311038900 Quest quest 2011'
SEVENSEAS = '311622000 Mariner sevenseas 2001|311513000 Voyager sevenseas 2003'
CRYSTAL = '311536000 Serenity serenity 2003|309168000 Symphony symphony 1995'
AIDA = '247187700 AIDAdiva sphinx 2007|247229700 AIDAbella sphinx 2008|247255400 AIDAluna sphinx 2009|247282500 AIDAblu sphinx 2010|247302900 AIDAsol sphinx 2011|247312900 AIDAmar sphinx 2012|247322800 AIDAstella sphinx 2013|247353800 AIDAprima aidaprima 2016|247385300 AIDAperla aidaprima 2017|247389200 AIDAnova aidaxl 2018|247435300 AIDAcosma aidaxl 2021'
MEIN = '248513000 1 meinlong 2018|248956000 2 meinlong 2019|229090000 3 meinschiff 2014|229678000 4 meinschiff 2015|256235000 5 meinschiff 2016|249660000 6 meinschiff 2017|256750000 7 meinlong 2024'
PANDO = '310857000 Iona iona 2020|310856000 Arvia iona 2022|310858000 Britannia britannia 2015'
COSTA = '247391900 Smeralda costaxl 2019|247431200 Toscana costaxl 2021|247258100 Pacifica concordia 2009|247187600 Serena concordia 2007|247311100 Favolosa concordia 2011|247313500 Fascinosa concordia 2012'
WINDSTAR = '309242000 Wind_Surf windsurf 1990|309163000 Wind_Star windstar 1986|311084000 Star_Pride starpride 1988|311083000 Star_Breeze starpride 1989|311085000 Star_Legend starpride 1992'
PONANT = "578000900 Le_Lapérouse ponant 2018|578001100 Le_Champlain ponant 2018|578001200 Le_Dumont-d'Urville ponant 2019|578001300 Le_Bougainville ponant 2019|578001500 Le_Bellot ponant 2020|578001400 Le_Jacques-Cartier ponant 2020"
CLIPPERS = '248785000 Star_Flyer starflyer 1991|248786000 Star_Clipper starflyer 1992'
RIVERS = '368297540 American_Serenade american 2023|368135920 American_Jazz american 2020|368046350 American_Song american 2018|368261060 American_Symphony american 2022'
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
        paint = icon_name(a) if k == 'icon' else r.big(a) if new else r.big(a, FAIRLY[k][0], FAIRLY[k][1], FAIRLY[k][2]) if k in FAIRLY else r.small(a + ' of the Seas') if k != 'enchantment' else r.small(a + ' of the Seas', 44, 146, 124)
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
    for i, a, k, y in rows(DISNEY): yield i, 'Disney ' + a, 'Disney', k, y, x.disney_name('Disney ' + a, k)
    for i, a, k, y in rows(MARGARITA): yield i, 'Margaritaville at Sea ' + a, 'Margaritaville', k, y, dict(Paradise=x.paradise_paint, Islander=x.islander, Beachcomber=x.beachcomber)[a]()
    for i, a, k, y in rows(CELEBRITY):
        own = l.celebrity(a, 'edge' if k == 'beyond' else k); yield i, 'Celebrity ' + a, 'Celebrity', k, y, l.tall(own, 1.069) if k == 'edge' else own
    for i, a, k, y in rows(PRINCESS): yield i, a + ' Princess', 'Princess', k, y, l.princess_name(a + ' Princess', dict(royalp='royal', grandp='grand', ruby='grand', caribbean='grand').get(k, k))
    for i, a, k, y in rows(HOLLAND): yield i, a, 'Holland America', k, y, l.hal_name(a, k)
    for i, a, k, y in rows(CUNARD): yield i, a, 'Cunard', k, y, f.cunard(a, k)
    for i, a, k, y in rows(VIKING): yield i, 'Viking ' + a, 'Viking', k, y, f.viking_name('Viking ' + a)
    for i, a, k, y in rows(OCEANIA): yield i, a, 'Oceania', k, y, f.oceania_name(a, k)
    for i, a, k, y in rows(AZAMARA): yield i, 'Azamara ' + a, 'Azamara', k, y, f.azamara_name('Azamara ' + a)
    for i, a, k, y in rows(REGENT): yield i, 'Seven Seas ' + a, 'Regent', k, y, f.regent_name('Seven Seas ' + a)
    for i, a, k, y in rows(SEVENSEAS): yield i, 'Seven Seas ' + a, 'Regent', k, y, u.mariner_name('Seven Seas ' + a)
    for i, a, k, y in rows(EXPLORA): yield i, 'Explora ' + a, 'Explora Journeys', k, y, u.explora_name('EXPLORA ' + a)
    for i, a, k, y in rows(RITZ): yield i, a, 'Ritz-Carlton', k, y, u.ritz_name(a)
    yield '249843000', 'Four Seasons I', 'Four Seasons', 'fourseasons', '2026', u.fourseasons_name('')
    for i, a, k, y in rows(SILVERSEA): yield i, 'Silver ' + a, 'Silversea', k, y, u.nova_name('Silver ' + a) if k == 'nova' else u.moon_name('Silver ' + a)
    for i, a, k, y in rows(SEABOURN): yield i, 'Seabourn ' + a, 'Seabourn', k, y, u.seabourn_name('Seabourn ' + a)
    for i, a, k, y in rows(CRYSTAL): yield i, 'Crystal ' + a, 'Crystal', k, y, u.crystal_name('Crystal ' + a)
    for i, a, k, y in rows(AIDA): yield i, a, 'AIDA', k, y, dict(sphinx=e.sphinx_name, aidaprima=e.prima_name, aidaxl=e.aidaxl_name)[k](a)
    for i, a, k, y in rows(MEIN): yield i, 'Mein Schiff ' + a, 'TUI Cruises', k, y, e.mein_name('Mein Schiff ' + a)
    for i, a, k, y in rows(PANDO): yield i, a, 'P&O Cruises', k, y, e.po_name(a)
    for i, a, k, y in rows(COSTA): yield i, 'Costa ' + a, 'Costa', k, y, e.costa_name('Costa ' + a, k)
    yield '311022500', 'Silver Spirit', 'Silversea', 'silverspirit', '2009', z.silver_name('Silver Spirit')
    yield '308628000', 'Silver Shadow', 'Silversea', 'shadow', '2000', z.silver_name('Silver Shadow')
    yield '308322000', 'Silver Whisper', 'Silversea', 'shadow', '2001', z.silver_name('Silver Whisper')
    yield '538012405', 'Seven Seas Prestige', 'Regent', 'prestige', '2026', z.prestige_name('Seven Seas Prestige')
    for i, a, k, y in rows(WINDSTAR): yield i, a, 'Windstar', k, y, dict(windsurf=z.sail_name, windstar=z.windstar_name, starpride=z.star_name)[k](a)
    for i, a, k, y in rows(PONANT): yield i, a, 'Ponant', k, y, z.ponant_name(a)
    for i, a, y in (('311001053', 'Emerald Azzurra', '2022'), ('311001261', 'Emerald Sakara', '2023')): yield i, a, 'Emerald', 'emerald', y, z.emerald_name(a)
    for i, a, y in (('308908000', 'SeaDream I', '1984'), ('308311000', 'SeaDream II', '1985')): yield i, a, 'SeaDream', 'seadream', y, z.seadream_name(a)
    for i, a, y in (('249639000', 'Marella Discovery', '1996'), ('311378000', 'Marella Discovery 2', '1995')): yield i, a, 'Marella', 'marella', y, z.marella_name(a)
    yield '215813000', 'Royal Clipper', 'Star Clippers', 'royalclipper', '2000', z.clipper_name('Royal Clipper')
    yield '247282900', 'Costa Deliziosa', 'Costa', 'deliziosa', '2010', z.deliziosa_name('Costa Deliziosa')
    for i, a, k, y in rows(CLIPPERS): yield i, a, 'Star Clippers', k, y, z.flyer_name(a)
    yield '227194000', 'Club Med 2', 'Club Med', 'clubmed', '1992', z.sail_name('Club Med 2')
    yield '259070000', 'Viking Octantis', 'Viking', 'octantis', '2022', z.octantis_name('Viking Octantis')
    yield '259144000', 'Viking Polaris', 'Viking', 'octantis', '2022', z.octantis_name('Viking Polaris')
    yield '368261120', 'Viking Mississippi', 'Viking', 'mississippi', '2022', z.mississippi_name('Viking Mississippi')
    for i, a, k, y in rows(RIVERS): yield i, a, 'American Cruise Lines', k, y, z.american_name(a)
    yield '311000934', 'Disney Adventure', 'Disney', 'adventure', '2026', t.adventure_name('Disney Adventure')
    for i, a, y in (('249129000', 'Mein Schiff Relax', '2025'), ('249712000', 'Mein Schiff Flow', '2026')): yield i, a, 'TUI Cruises', 'relax', y, t.relax_name(a)
    for i, a, k, y in (('310556000', 'Aurora', 'aurora', '2000'), ('310459000', 'Arcadia', 'arcadia', '2005')): yield i, a, 'P&O Cruises', k, y, t.pando_name(a)
    for i, a, y in (('311000930', 'Seabourn Venture', '2022'), ('311001081', 'Seabourn Pursuit', '2023')): yield i, a, 'Seabourn', 'venture', y, t.venture_name(a)
    yield '311000932', 'Silver Endeavour', 'Silversea', 'endeavour', '2021', t.endeavour_name('Silver Endeavour')
    for i, a, k, y in (('309027000', 'Silver Cloud', 'cloud', '1994'), ('308814000', 'Silver Wind', 'wind', '1995')): yield i, a, 'Silversea', k, y, t.cloud_name(a)
    yield '735060058', 'Silver Origin', 'Silversea', 'origin', '2020', t.origin_name('Silver Origin')
    yield '735059945', 'Celebrity Flora', 'Celebrity', 'flora', '2019', t.flora_name('Celebrity Flora')
    for i, a, k, y in (('310610000', 'Azura', 'azura', '2010'), ('310562000', 'Ventura', 'ventura', '2008')): yield i, a, 'P&O Cruises', k, y, t.azura_name(a)
    yield '247353700', 'Costa Diadema', 'Costa', 'diadema', '2014', t.diadema_name('Costa Diadema')
    yield '311050600', 'Seven Seas Navigator', 'Regent', 'navigator', '1999', t.navigator_name('Seven Seas Navigator')
    for i, a, k, y in (('215767000', 'Europa', 'europa', '1999'), ('229378000', 'Europa 2', 'europa2', '2013')): yield i, a, 'Hapag-Lloyd', k, y, t.europa_name(a)
    for i, a, y in (('215768000', 'Hanseatic Nature', '2019'), ('215766000', 'Hanseatic Inspiration', '2019'), ('215973000', 'Hanseatic Spirit', '2021')): yield i, a, 'Hapag-Lloyd', 'hanseatic', y, t.hanseatic_name(a)
    for i, a, k, y in rows(LADIES): yield i, a + ' Lady', 'Virgin', k, y, [SPLIT] + lady_paint(a)

def lines():
    """W: a class, with 'own' where the ship's paint goes. B: a ship. D: a port. I: what stands behind the ships in a port, by the name at the end of its line D."""
    import json; js = lambda v: json.dumps(v, separators=(',', ':'), ensure_ascii=True)
    from ship_ports import ports as harbors
    from ship_party import PARTS, shore
    whole = lambda s: [[int(v) if isinstance(v, float) and v == int(v) else v for v in q] for q in flat(s)]
    # On the blue bows portholes get a pale frame, or they can hardly be seen.
    blue = lambda o: [t for s in flat(o) for t in (framed(s, '#b9c6d6', .5) if s[0] == 'win' and s[3] > SKY - 66 and s[1] < 430 and s[5] < 7.5 else [s])]
    side = lambda k, a: whole(blue(a())) if k in bow or k == 'excel' else whole(a())
    out = ['W' + k + '\t%d\t%d\t' % (l, b) + js(side(k, a)) + '\t' + js(whole(t())) for k, (a, t, l, b) in {**CLASSES, **BOATS, **PARTS}.items()]
    out += ['\t'.join(('B' + i, a, l, k, y, js(whole(own)))) for i, a, l, k, y, own in fleet()]
    from ship_shores import SHORES
    from ship_scenes import DRAWINGS
    out += ['I' + k + '\t' + js(whole(f())) for k, f in {**SHORES, 'party': shore, **{'at-' + k: f for k, f in DRAWINGS.items()}}.items()]
    from ship_berths import berths, turning, anchors
    return out + ['\t'.join(['D' + p[0]] + p[1:] + [p[0] if p[0] in SHORES else '', berths(p[0]), turning(p[0]), anchors(p[0])]).rstrip('\t') for p in harbors()]
