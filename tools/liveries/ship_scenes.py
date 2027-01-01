"""Places that ships sail past or through without calling there, and what a ship's card shows then: lines "Q scene", "Q pass" and "I at-...".

    Q scene <tab> name here <tab> name <tab> a few words <tab> where <tab> drawing <tab> movements
    Q pass <tab> name here <tab> name <tab> how schedules call it <tab> from-to <tab> always <tab> turn <tab> tempo <tab> path

A new place needs only this file, no new app. A new kind of movement needs the app (ScenicArt.java); one that an app doesn't know it leaves out.

A scene is shown while the ship is inside one of the circles "lat,lon,km" and isn't in port. The first that fits counts, so small ones come first. Name and
words stand below the picture, on the right: about 18 and 24 letters. The drawing stands on the water, 1000 wide and up to 330 high, like those of ports in
ship_shores.py; the ship hides the middle up to about 200. "-": only the sea. Movements, with a space between:

    water:aabbcc,aabbcc     calm water, the color far off and near by. Without it the sea has the waves that it really has there
    birds  buoys  boats  freighter  ferry     birds, a buoy going by, sailing boats, a container ship, a small red boat behind the ship
    floes  penguins  whale                    ice, penguins on a floe, a whale's tail in front of the ship
    calve:333                                 ice breaks off at that place, from the left in points of 368
    erupt:183,94                              a volcano throws out fire there, so many points from the left and up from the water
    locks:150                                 the ship is in a lock. Sailing about this course it is lifted, the other way round let down

A pass is for the schedules and for where a ship is that nobody hears. How schedules call it: the beginning, capital letters only, | between several. from-to:
minutes of the day on the clock there, for schedules without times. always yes: every ship whose way leads through takes that long, whether a schedule has it or
not. turn: the point of the path, from 0, where a ship turns that goes back the way it came; -1 when none does. tempo: "share of the path,share of the time",
from 0,0 on; for a dead end the time ends at the share that the way in takes. path: lat,lon ... Look at each on a satellite photo: never over land.

In plans.txt a ship's stop at such a place has * and its name instead of a port's code. Apps before the one after 1.20.0 skip all that.
"""
import math, os
from ship_shores import *
from ship_shores import G, H, P, S, F, circle, land, palms, cables, mixed, firs, falls, houses, steeple, hung, amador

J1,J2=('#8fb3a2','#5f8f7a'),('#3f8a58','#24603c')
def crowns(x0,x1,up,r,c=('#2f7a4a','#1d5234'),seed=3):
    "A row of round tree tops, each a little different."
    o=[];x=x0;i=seed
    while x<x1:
        k=r*(.75+(i*37%11)*.05); u=up+(i*53%9)*r*.05; col=(c[0],mixed(c[0],'#a9c94a',.22),mixed(c[0],'#123a26',.3))[i%3]
        o+=[G(col,c[1],u+k,u-k,*circle(x,u,k,k*.82))]; o+=[P('#30ffffff',*circle(x-k*.25,u+k*.35,k*.4,k*.22))]; x+=k*1.15; i+=1
    return o
def mist(u,c='#8cffffff',h=34): return [G('#00ffffff',c,u+h,u,(0,u+h),(1000,u+h),(1000,u),(0,u)),G(c,'#00ffffff',u,u-h*.7,(0,u),(1000,u),(1000,u-h*.7),(0,u-h*.7))]
def jungle(top,seed=1,r=22): return land(*J1,(0,top+70),(220,top+110),(480,top+64),(760,top+120),(1000,top+80))+mist(top+40)+land(*J2,(0,top+6),(300,top+26),(640,top+4),(1000,top+22))+crowns(-10,1010,top-6,r*1.1,seed=seed+4)+crowns(-10,1010,top*.45,r,('#37874f','#1f5a38'),seed)
def locks():
    return jungle(70,2)+palms(120,300,690,880,up=40,h=110)
def lake():
    o=land(*J1,(0,96),(200,150),(430,100),(700,160),(1000,110))+mist(70)+land('#5b9a78','#3a7357',(0,54),(260,84),(560,44),(820,90),(1000,60))+mist(34,'#60ffffff',18)
    for x0,x1,h,s in ((-30,210,34,1),(330,500,20,5),(740,1030,40,8)):
        o+=[P('#a8894e',(x0,0),(x0+12,6),(x1-12,6),(x1,0))]+crowns(x0+14,x1-8,h*.5+6,h*.62,seed=s)+crowns(x0+40,x1-34,h+10,h*.6,('#3f9055','#1f5a38'),seed=s+2)
    o+=palms(70,820,930,up=26,h=90)
    for x,h in ((262,40),(282,26),(560,34),(604,22),(690,44)): o+=[S('#8a7a66',3.4,(x,0),(x+2,h)),S('#8a7a66',2,(x+1,h*.6),(x+11,h*.85)),S('#8a7a66',1.8,(x+1,h*.45),(x-8,h*.7))]
    return o
def cut():
    o=land(*J1,(0,150),(160,190),(420,110),(640,90),(860,200),(1000,170))
    def hill(x0,x1,top,flip):
        o=[];n=6
        for i in range(n):
            a=i/n; w=(x1-x0)*(1-a*.72); lo=top*i/n; hi=top*(i+1)/n
            l,r=(x0,x0+w) if not flip else (x1-w,x1)
            k=12; q=((l,lo),(l,hi),(r-k,hi),(r,lo)) if not flip else ((l,lo),(l+k,hi),(r,hi),(r,lo))
            o+=[G(('#c79b6a','#b98656','#cda679')[i%3],('#9a7048','#8d6440')[i%2],hi,lo,*q)]
            o+=crowns(l+(8 if not flip else 14),r-(10 if not flip else 2),hi+1,13,('#4f9a58','#2c6a40'),seed=i+1)
            for j in range(3): x=l+(r-l)*(.2+.27*j); o+=[S('#40604028',2,(x,hi-3),(x+4,lo+5))]
        return o
    o+=cables(-10,1010,150,(300,700),150,'#f2f4f2','#dfe6ea',12,piers=2000)
    o+=hill(-20,330,190,False)+hill(700,1020,165,True)+crowns(-10,170,8,13,seed=3)+crowns(860,1010,8,13,seed=6)
    return o
def end():
    return amador()

def peaks(c1,c2,pts,snow='#f4f8fa',line=.55):
    "Jagged mountains with snow on top. pts: x, top, half its width."
    o=[]
    for x,h,w in pts:
        o+=[G(c1,c2,h,0,(x-w,0),(x-w*.55,h*.42),(x-w*.3,h*.7),(x,h),(x+w*.22,h*.78),(x+w*.5,h*.5),(x+w,0))]
        o+=[P('#26000000',(x,h),(x+w*.22,h*.78),(x+w*.5,h*.5),(x+w,0),(x+w*.25,0),(x+w*.05,h*.45))]
        o+=[P(snow,(x-w*.42,h*.56),(x-w*.3,h*.7),(x,h),(x+w*.22,h*.78),(x+w*.44,h*.56),(x+w*.26,h*.66),(x+w*.12,h*.52),(x,h*.68),(x-w*.14,h*.5),(x-w*.26,h*.64))]
    return o
def glacier():
    o=peaks('#8ea3b8','#6d8196',[(110,290,230),(880,300,250),(420,240,240),(640,260,220)])
    o+=[G('#eef6fb','#9fd0e8',200,0,(130,0),(150,110),(300,142),(420,204),(500,226),(570,200),(680,146),(900,112),(935,0))]
    o+=[S('#8cc4e0',2,(500,206),(470,130),(400,92)),S('#8cc4e0',2,(520,206),(560,136),(640,92)),S('#b8dcec',2,(510,206),(512,130),(520,92)),S('#c3b9a8',3,(440,186),(390,128),(300,98))]
    x=130;i=0
    while x<935:
        w=16+i*37%15; h=100+(i*53%11)*4; o+=[H(('#d8eef8','#b9dff0','#e9f6fb')[i%3],('#6fb7d9','#4f9fc8','#86c5e2')[i%3],x,x+w,(x,0),(x+1,h-8),(x+w*.4,h),(x+w,h-5-i%3*3),(x+w,0)),S('#3f90bd',1.4,(x+w,0),(x+w-1,h-8)),S('#55ffffff',1.6,(x+w*.3,8),(x+w*.36,h-10))]; x+=w; i+=1
    return o+[G('#4a6a5c','#2c463c',80,0,(-10,0),(-10,84),(60,64),(110,38),(160,0)),G('#4a6a5c','#2c463c',80,0,(900,0),(940,44),(950,74),(1010,88),(1010,0))]+firs(0,100,10,44,6)+firs(945,1010,10,46,5)
def fjord():
    o=land('#a9bccb','#7f97a8',(0,200),(300,120),(500,70),(700,130),(1000,210))
    def cliff(x0,x1,h,flip,c):
        q=[(0,h),(.18,h*.97),(.34,h*.84),(.46,h*.6),(.62,h*.5),(.78,h*.2),(1,0)]
        pts=[((x0+(x1-x0)*a) if not flip else (x1-(x1-x0)*a),b) for a,b in q]; e=x0 if not flip else x1
        return [G(c[0],c[1],h,0,(e,0),*pts)]+[S('#2a000000',3,(pts[i][0]*.85+e*.15,pts[i][1]*.94),(pts[i][0]*.8+e*.2,pts[i][1]*.35)) for i in range(1,5)]
    o+=cliff(160,560,230,False,('#8a9b93','#5f7a6c'))+cliff(520,860,210,True,('#8a9b93','#5f7a6c'))
    o+=cliff(-20,330,318,False,('#7d8a80','#3f6a50'))+cliff(690,1020,300,True,('#7d8a80','#3f6a50'))
    o+=[P('#f2f6f8',(-20,318),(40,309),(70,296),(30,288),(0,296),(-20,284)),P('#f2f6f8',(1020,300),(960,291),(930,280),(970,274),(1020,280))]
    for x,w,hi in ((96,9,256),(118,6,226),(140,8,192),(160,5,176),(880,8,196)): o+=falls(x,w,6,hi)
    return o+land('#4f9a5f','#2f6a44',(0,26),(300,8),(500,4),(700,8),(1000,26))+houses(30,110,18,26,26)+steeple(930,20,16,46,'#ffffff','#a8433a')
def golden(): 
    return land('#9fae8c','#70875f',(0,60),(200,96),(420,50),(620,40),(830,110),(1000,130))+land('#b9a66a','#87804c',(0,26),(160,54),(300,12),(700,10),(880,64),(1000,84))+hung(-40,1040,118,250,760,186,'#c8452f')+mist(34,'#a0ffffff',26)
def stromboli():
    o=[G('#5d5a62','#3c5a46',262,0,(150,0),(260,70),(350,142),(430,222),(478,256),(500,246),(524,258),(560,226),(640,140),(750,66),(880,0))]
    o+=[P('#33000000',(524,258),(560,226),(640,140),(750,66),(880,0),(600,0),(540,130)),P('#4a4348',(430,222),(478,256),(500,246),(520,200),(470,90),(380,20),(330,30),(380,120))]
    o+=[F('#ff8a3a',5,(490,246),(470,190),(452,130),(420,70)),F('#ffd27a',2,(490,246),(471,190),(453,132))]
    return o+crowns(640,850,12,13,('#4f7a4a','#2c4a34'),seed=2)+houses(690,810,6,22,22,('#ffffff','#f4efe4'),('#dfe5e8',))
def antarctica():
    o=peaks('#b9cbdb','#8fa9c0',[(140,250,260),(400,300,250),(690,270,260),(930,310,240)])
    o+=[G('#ffffff','#cfe3ef',110,0,*[(0,0),(0,96),(140,70),(300,104),(470,60),(640,92),(820,66),(1000,110),(1000,0)])]
    def berg(x,w,h): return [G('#ffffff','#a9d8ec',h,0,(x,0),(x+w*.08,h*.7),(x+w*.3,h),(x+w*.52,h*.82),(x+w*.7,h*.9),(x+w*.93,h*.4),(x+w,0)),P('#557fc0dd',(x+w*.52,h*.82),(x+w*.7,h*.9),(x+w*.93,h*.4),(x+w,0),(x+w*.6,0))]
    return o+berg(20,150,96)+berg(800,190,120)
def passage():
    return peaks('#9fb2bf','#7d93a0',[(200,230,260),(520,200,240),(800,250,280)])+land('#6f9a92','#4a7568',(0,130),(260,90),(520,140),(760,84),(1000,140))+mist(74)+land('#3f7460','#28503f',(0,60),(300,84),(600,46),(1000,78))+firs(-10,1010,26,74,26)+firs(-10,1010,0,62,24)


def horn():
    """The last cliff of America, gray and bare, with its lighthouse."""
    o = land('#9fb0bb', '#7d919e', (0, 40), (240, 96), (420, 60), (700, 30), (1000, 0)) + mist(36, '#70ffffff', 20)
    o += [G('#7b8078', '#4b5a4c', 236, 0, (520, 0), (560, 44), (610, 84), (650, 150), (700, 206), (740, 236), (780, 214), (830, 196), (880, 150), (960, 120), (1010, 96), (1010, 0))]
    o += [P('#30000000', (740, 236), (780, 214), (830, 196), (880, 150), (960, 120), (1010, 96), (1010, 0), (790, 0), (770, 110)), P('#33ffffff', (650, 150), (700, 206), (740, 236), (716, 170), (690, 90))]
    for x, a, b in ((590, 62, 8), (640, 120, 12), (690, 170, 20), (830, 170, 20), (900, 120, 14)): o += [S('#33202c28', 3, (x, a), (x + 8, b))]
    o += [G('#8a8f86', '#56625a', 40, 0, (486, 0), (498, 30), (512, 18), (522, 0))]
    return o + [P('#f4f6f6', (958, 118), (961, 150), (971, 150), (974, 118)), P('#c8452f', (959, 128), (960, 138), (972, 138), (973, 128)), P('#c8452f', (960, 150), (966, 160), (972, 150))]


def milford():
    """Steep green walls straight out of the water, with waterfalls."""
    def wall(x0, x1, h, flip, c):
        q = [(0, h), (.14, h * .98), (.27, h * .8), (.4, h * .74), (.55, h * .46), (.74, h * .3), (.9, h * .08), (1, 0)]
        pts = [(x0 + (x1 - x0) * (1 - a if flip else a), b) for a, b in q]; e = x1 if flip else x0
        return [G(c[0], c[1], h, 0, (e, 0), *pts)] + [S('#26000000', 3, (pts[i][0] * .85 + e * .15, pts[i][1] * .94), (pts[i][0] * .8 + e * .2, pts[i][1] * .3)) for i in range(1, 6)]
    o = land('#8fa9a8', '#6b8a84', (0, 150), (320, 90), (520, 60), (760, 110), (1000, 170)) + mist(60)
    # Mitre Peak
    o += [G('#7f8f86', '#3c6650', 300, 0, (330, 0), (430, 96), (500, 190), (556, 262), (590, 300), (622, 266), (664, 214), (730, 140), (800, 70), (880, 0)), P('#26000000', (590, 300), (622, 266), (664, 214), (730, 140), (800, 70), (880, 0), (640, 0), (600, 150)), P('#eaf1f4', (570, 277), (590, 300), (610, 280), (596, 286), (586, 276))]
    o += wall(-20, 380, 290, False, ('#62786a', '#2f5f47')) + wall(790, 1020, 250, True, ('#62786a', '#2f5f47'))
    for x, w, hi in ((120, 9, 236), (150, 5, 200), (925, 8, 190)): o += falls(x, w, 6, hi)
    return o + crowns(-10, 300, 14, 12, ('#3f7f55', '#1f4f38'), 2) + crowns(830, 1010, 12, 12, ('#3f7f55', '#1f4f38'), 5)


DRAWINGS = dict(locks=locks, lake=lake, cut=cut, amador=amador, glacier=glacier, fjord=fjord, golden=golden, stromboli=stromboli, antarctica=antarctica, passage=passage, milford=milford)
GREEN, ICE = 'water:6fa79c,2a6a6c', 'water:7fbcc4,2f7f92'
NORTH = 'water:6a958f,25545c birds whale'
SCENES = [
    ('gatun', 'Gatun Locks', 'Panama Canal', '9.2725,-79.918,1.7', 'locks', 'locks:160'),
    ('pedro-miguel', 'Pedro Miguel Locks', 'Panama Canal', '9.0172,-79.6175,1', 'locks', 'locks:330'),
    ('miraflores', 'Miraflores Locks', 'Panama Canal', '8.9965,-79.6005,1.5', 'locks', 'locks:330'),
    ('bridge', 'Bridge of the Americas', 'Panama Canal', '8.945,-79.566,5', 'amador', GREEN + ' birds buoys'),
    ('cut', 'Culebra Cut', 'Panama Canal', '9.045,-79.648,3.6 9.083,-79.677,3.3', 'cut', 'water:7fa08a,3f6f62 buoys'),
    ('gatun-lake', 'Gatun Lake', 'Panama Canal', '9.19,-79.86,12 9.13,-79.75,9', 'lake', GREEN + ' birds freighter buoys'),
    ('canal-entrance', 'Panama Canal', 'At the Caribbean end', '9.33,-79.92,5', 'lake', GREEN + ' birds freighter buoys'),
    ('glacier-bay', 'Glacier Bay', 'Ice breaks off here', '58.95,-136.9,16', 'glacier', ICE + ' calve:333 floes'),
    ('glacier-bay-south', 'Glacier Bay', 'On the way to the ice', '58.66,-136.2,33', 'passage', NORTH),
    ('hubbard', 'Hubbard Glacier', 'Ice breaks off here', '59.97,-139.53,20', 'glacier', ICE + ' calve:333 floes'),
    ('tracy-arm', 'Tracy and Endicott Arm', 'Ice breaks off here', '57.64,-133.3,18 57.53,-133.0,16 57.87,-133.3,18', 'glacier', ICE + ' calve:333 floes'),
    ('college-fjord', 'College Fjord', 'Ice breaks off here', '61.15,-147.85,16', 'glacier', ICE + ' calve:333 floes'),
    ('inside-passage', 'Inside Passage', 'Whales live here', '50.13,-125.35,28 50.47,-126.2,36 53.5,-129.55,42 54.9,-131.2,22 56.27,-132.95,14 56.7,-132.95,18 57.6,-134.1,40 58.2,-135.2,26', 'passage', NORTH),
    ('geiranger', 'Geirangerfjord', 'Norway', '62.13,7.1,12', 'fjord', 'water:5f9c96,1f5f6c birds ferry'),
    ('sogne', 'Sognefjord', 'Norway', '61.12,5.9,22 61.12,6.7,24 60.95,7.1,18', 'fjord', 'water:5f9c96,1f5f6c birds ferry'),
    ('hardanger', 'Hardangerfjord', 'Norway', '60.1,6.0,18 60.35,6.5,22', 'fjord', 'water:5f9c96,1f5f6c birds ferry'),
    ('troll', 'Trollfjord', 'Norway', '68.37,14.95,8', 'fjord', 'water:5f9c96,1f5f6c birds ferry'),
    ('fjords', 'Norwegian fjords', 'Norway', '62.25,6.75,16 61.85,6.3,26 59.0,6.15,12 62.55,7.4,10', 'fjord', 'water:5f9c96,1f5f6c birds ferry'),
    ('golden-gate', 'Golden Gate Bridge', 'San Francisco', '37.8199,-122.4783,2.6', 'golden', 'boats birds'),
    ('stromboli', 'Stromboli', 'An active volcano', '38.79,15.21,13', 'stromboli', 'erupt:183,94'),
    ('milford', 'Milford Sound', 'New Zealand', '-44.62,167.86,9', 'milford', 'water:5f9c96,1f5f6c birds'),
    ('cape-horn', 'Cape Horn', 'Southern tip of America', '-55.98,-67.27,28', 'horn', 'birds'),
    ('antarctica', 'Antarctica', 'Penguins live here', '-64,-61,420 -68,-69,300 -62.3,-59,160', 'antarctica', 'water:6fa3bd,1f5478 floes penguins'),
]
DRAWINGS['horn'] = horn


def canal():
    """The path is the lane of assets/lanes.txt as far as the Bridge of the Americas. Marks: a place, and how many of ten hours a ship has been going by then, from what Viking Sky and others took."""
    for l in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'assets', 'lanes.txt'), encoding='utf-8'):
        if l.startswith('Panama Canal\t'): way = [tuple(map(float, p.split(','))) for p in l.split('\t')[1].split()]
    way = way[:way.index((8.9428, -79.5647)) + 1]
    km = lambda p, q: math.hypot((p[0] - q[0]) * 111.2, (p[1] - q[1]) * 109.8)
    far = [0]
    for p, q in zip(way, way[1:]): far.append(far[-1] + km(p, q))
    def along(lat):  # It only runs south near the locks, so the latitude is enough there.
        for i in range(1, len(way)):
            if way[i][0] <= lat <= way[i - 1][0]: return far[i - 1] + (far[i] - far[i - 1]) * (way[i - 1][0] - lat) / (way[i - 1][0] - way[i][0])
    marks = [(9.286, 1.2), (9.2605, 2.9), (9.1118, 5.9), (9.025, 7.2), (9.011, 7.7), (9.003, 8), (8.988, 9.1)]
    tempo = ' '.join(['0,0'] + ['%.3f,%.3f' % (along(a) / far[-1], t / 10) for a, t in marks] + ['1,1'])
    return way, way.index((9.2305, -79.9069)), tempo


def passes():
    way, turn, tempo = canal()
    path = lambda w: ' '.join('%s,%s' % p for p in w)
    out = [('canal', 'Panama Canal', 'PANAMACANAL', '360-930', 'yes', turn, tempo, path(way))]
    for name, called, as_, hours, tempo, w in (
            ('glacier-bay', 'Glacier Bay', 'GLACIERBAY', '420-960', '0,0 1,.38', ((58.37, -136.05), (58.5, -136.07), (58.6, -136.02), (58.72, -136.17), (58.79, -136.42), (58.86, -136.6), (58.91, -136.82), (59.0, -136.98), (59.04, -137.04))),
            ('hubbard', 'Hubbard Glacier', 'HUBBARD', '480-840', '0,0 1,.35', ((59.55, -140.1), (59.75, -139.85), (59.88, -139.6), (59.98, -139.52))),
            ('tracy-arm', 'Tracy Arm', 'TRACYARM|ENDICOTT|DAWESGLACIER', '420-780', '0,0 1,.38', ((57.74, -133.68), (57.749, -133.6), (57.718, -133.522), (57.682, -133.422), (57.642, -133.29), (57.58, -133.16), (57.514, -133.076), (57.507, -132.948), (57.503, -132.817))),
            ('college-fjord', 'College Fjord', 'COLLEGEFJORD', '1020-1320', '0,0 1,.4', ((60.763, -148.236), (60.872, -148.213), (60.97, -148.145), (61.046, -147.99), (61.155, -147.861), (61.225, -147.772))),
            ('milford', 'Milford Sound', 'FJORDLAND|MILFORDSOUND', '480-660', '0,0 1,.4', ((-44.53, 167.75), (-44.567, 167.802), (-44.593, 167.812), (-44.607, 167.832), (-44.615, 167.869), (-44.639, 167.899), (-44.66, 167.91))),
            ('antarctica', 'Antarctica', 'ANTARCTIC|PARADISEBAY|GERLACHE', '480-1140', '0,0 1,.4', ((-64.2, -61.6), (-64.6, -62.7), (-64.74, -63.02)))):
        out.append((name, called, as_, hours, 'no', len(w) - 1, tempo, path(w)))
    out.append(('cape-horn', 'Cape Horn', 'CAPEHORN', '480-720', 'no', -1, '0,0 1,1', path(((-56.1, -67.9), (-56.05, -67.28), (-55.95, -66.7)))))
    return out


def lines():
    """For tables.py."""
    assert all(d in DRAWINGS or d == '-' for _, _, _, _, d, _ in SCENES)
    assert all(len(n) <= 23 and len(t) <= 24 for _, n, t, _, _, _ in SCENES)
    return [('scene', i, n, t, w, 'at-' + d if d != '-' else d, m) for i, n, t, w, d, m in SCENES] + [('pass', *p) for p in passes()]
