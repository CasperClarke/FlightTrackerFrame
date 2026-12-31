"""Where cruise ships really lay in the last twelve months, against the berths.

python3 year.py fetch                 one place every 2 hours for every ship in the livery file: 238 ships in about 25 minutes. Never beside another
                                      program that asks there. ships.py has to run first: it knows where on the ship the antenna is.
python3 year.py                       what it would change
python3 year.py write [CODES]         changes fixes.txt, lines.txt and chosen.json. Run final.py for these ports before, not twice in a row:
                                      it starts from what final.py made of the old lines.
python3 year.py missing               places where three or more calls were made and no port of ours is within 9 km

A place with 3 calls of the same course is a berth, if land or a pier is beside it; with 1 or 2 only right at a quay, and with 1 only in ports with
fewer than 12 calls. A berth more than 40 m along or 9 m aside of where 3 or more ships lay moves there. Berths nobody used in a port with 12 calls go. The most used comes
first, and a line is put at the berth it uses most and at later ones that take a fifth or more of its calls (the app takes the first row that names it). Berths in HAND and docks stay as they are."""
import collections,datetime,glob,json,math,os,pickle,statistics as S,subprocess,sys,time
A_=sys.argv[1:]; sys.argv=sys.argv[:1]; W='write' in A_; only=[a for a in A_ if a.isupper()]
from geo import *; from lib import *; from tempo import km,clock
T=OUT+'/year'; LIV=HERE+'/../../assets/liveries.txt'
def rel(q,m): a=math.radians(m[2]); dx,dy=q[0]-m[0],q[1]-m[1]; return abs(dx*math.sin(a)+dy*math.cos(a)),abs(dx*math.cos(a)-dy*math.sin(a))
def fetch():
    os.makedirs(T,exist_ok=True); z='%Y-%m-%dT%H:%M:%SZ'; now=datetime.datetime.now(datetime.timezone.utc); a0=(now-datetime.timedelta(days=365)).strftime(z)
    for u in [l[1:].split('\t')[0].split(',')[0] for l in open(LIV,encoding='utf-8') if l[0]=='B' and l[1:2].isdigit()]:
        a=now.strftime(z)
        for n in range(4):   # at most 1000 places an answer, the newest first: the next question ends where this answer began
            to=f'{T}/{u}-{n}.json'
            while not os.path.exists(to):
                t0=time.time(); r=subprocess.run(['curl','-sS','-m','40','-A','FlightFrame/1.0','-w','%{http_code}','-o',to+'.part',f'https://ais.openwaters.io/v1/vessels/{u}/track?limit=1000&interval=7200s&from={a0}&to={a}'],capture_output=True,text=True).stdout
                time.sleep(max(.3,3.3-time.time()+t0))
                if r=='200': os.rename(to+'.part',to)
                elif r=='429': time.sleep(65)
                else: print(u,r,flush=True); break
            if not os.path.exists(to): break
            q=json.load(open(to))['properties']
            if not q.get('truncated') or not q.get('times'): break
            a=q['times'][0]
def stops():
    """[(lat,lon of the ship's middle,heading or -1,swing,length,name,hours,status,since,mmsi)]"""
    D={}
    for key,v in json.load(open(OUT+'/seen.json')).items(): D[key.split(' ')[0]]=(v[7] or 0,v[8] or 0,v[9] or 0,v[10] or 0,v[0] or '',v[11] or 0)
    by=collections.defaultdict(dict); out=[]
    for f in glob.glob(T+'/*.json'):
        d=json.load(open(f)); g,q=d['geometry'],d['properties']
        if not g or g['type']!='LineString': continue
        for t,c,s,n,h in zip(q['times'],g['coordinates'],q['sog'],q['nav_status'],q['heading']):
            if s is not None: by[os.path.basename(f).split('-')[0]][clock(t)]=(c,s,n,h)
    for u,m in by.items():
        t=[(k,)+m[k] for k in sorted(m)]; i=0
        while i<len(t):
            j=i
            while t[i][2]<.7 and j+1<len(t) and t[j+1][2]<.7 and km(t[i][1],t[j+1][1])<.9 and t[j+1][0]-t[j][0]<14*3600: j+=1
            w=t[i:j+1]; i=j+1
            if len(w)<2: continue
            hs=[x[4] for x in w if x[4] is not None and 0<=x[4]<360]; bw,st,pt,sb,nm,L=D.get(u,(0,0,0,0,'?',0)); lo,la=S.median(x[1][0] for x in w),S.median(x[1][1] for x in w); h=sw=-1
            if hs:
                h=math.degrees(math.atan2(S.mean(math.sin(math.radians(x)) for x in hs),S.mean(math.cos(math.radians(x)) for x in hs)))%360; sw=max(abs((x-h+180)%360-180) for x in hs)
                a=math.radians(h); f_,r_=(bw-st)/2,(sb-pt)/2; la+=(f_*math.cos(a)-r_*math.sin(a))/111200; lo+=(f_*math.sin(a)+r_*math.cos(a))/111200/math.cos(math.radians(la))
            out.append((la,lo,h,sw,bw+st or L,nm,(w[-1][0]-w[0][0])/3600,collections.Counter(x[3] for x in w).most_common(1)[0][0],w[0][0],u))
    return out
if 'fetch' in A_: fetch(); sys.exit()
C=stops()
if 'missing' in A_:
    M=[]
    for q in C:
        if q[6]<3 or q[4]<100 or any(km((q[1],q[0]),(v[2],v[1]))<9 for v in P.values() if abs(v[1]-q[0])<.2): continue
        for m in M:
            if km((q[1],q[0]),(m[0][1],m[0][0]))<6: m.append(q); break
        else: M.append([q])
    for m in sorted(M,key=len,reverse=True):
        if len(m)>2: print(len(m),'calls %.4f,%.4f'%(S.median(q[0] for q in m),S.median(q[1] for q in m)),sorted({q[5] for q in m})[:4])
    sys.exit()
from shapely.geometry import Polygon,box; from shapely import wkb; from shapely.ops import unary_union; from shapely.strtree import STRtree
def hl(x,y,c,L,w=34): a=math.radians(c); u=(math.sin(a),math.cos(a)); v=(math.cos(a),-math.sin(a)); return Polygon([(x+u[0]*i*L/2+v[0]*j*w/2,y+u[1]*i*L/2+v[1]*j*w/2) for i,j in((1,1),(1,-1),(-1,-1),(-1,1))])
LINE={}
for l in open(LIV,encoding='utf-8'):
    if l[0]=='B' and l.count('\t')>=4: f=l[1:].split('\t'); LINE[f[0].split(',')[0]]=f[2]
HAND={'MXCZM','HNRTB','DOPOP','VISTT','BSOCE','KYGEC','BSHMC','FRVFM'}
byp={}
for q in C:   # every stop belongs to the nearest port
    n=sorted((math.hypot((v[1]-q[0]),(v[2]-q[1])*math.cos(math.radians(q[0])))*111.2,k) for k,v in P.items() if abs(v[1]-q[0])<.2)
    if n and n[0][0]<9: byp.setdefault(n[0][1],[]).append(q)
def groups(k):
    g=G(*P[k][1:]); al,an=[],[]
    for la,lo,h,sw,L,nm,hrs,st,t,u in sorted(byp.get(k,[]),key=lambda q:-q[4]):
        x,y=g.xy(la,lo)
        if hrs<3 or L<100: continue
        if st==1 or sw>15: an.append((x,y)); continue
        if h<0: continue
        for c in al:
            l,w=rel((x,y,h),c[0])
            if l<110 and w<28 and abs((h-c[0][2]+90)%180-90)<12: c.append((x,y,h,L,u)); break
        else: al.append([(x,y,h,L,u)])
    out=[]
    for c in sorted(al,key=lambda c:-len(c)): out.append(dict(x=S.median(q[0] for q in c),y=S.median(q[1] for q in c),c=c[0][2] if S.median(abs((q[2]-c[0][2]+180)%360-180) for q in c)<90 else (c[0][2]+180)%360,L=min(330,max(q[3] for q in c)),n=len(c),who=collections.Counter(LINE.get(str(q[4]),'?') for q in c)))
    return g,out,an
def off(k,g,b):   # sideways off the land, by at most 28 m
    quay(k,g,dict(x=b[0],y=b[1],c=b[2],L=b[4])); a=math.radians(b[2]); v=(math.cos(a),-math.sin(a)); best=None
    for e in sorted(range(-28,29,4),key=abs):
        H=hl(b[0]+v[0]*e,b[1]+v[1]*e,b[2],b[4]); s=H.intersection(quay.land).area/H.area
        if best is None: first=s
        if best is None or s<best[0]-.02: best=(s,e)
        if s<.02: break
    s,e=best; e=e if first<.6 else 0; return [b[0]+v[0]*e,b[1]+v[1]*e,*b[2:]],first
def quay(k,g,m):   # a berth has land or a pier beside it
    if k not in quay.m:
        o=pickle.load(open(f'{D}/{k}.pkl','rb')); w=[wkb.loads(q[3]) for q in o['w']]; quay.m={k:(w,STRtree(w),[wkb.loads(q[3]) for q in o['i']])}
    w,t,i=quay.m[k]; la,lo=g.ll(m['x'],m['y']); e=700/111200; f=math.cos(math.radians(la)); bb=box(lo-e/f,la-e,lo+e/f,la+e); land=g.geom(bb.difference(unary_union([w[int(j)].intersection(bb) for j in t.query(bb)]).buffer(1e-7))); H=hl(m['x'],m['y'],m['c'],m['L'])
    quay.land=land
    return min([H.distance(land)]+[H.distance(g.geom(p)) for p in i if p.intersects(bb)])
quay.m={}
p=HERE+'/fixes.txt'; F=[l for l in open(p).read().split('\n') if l]; idx={l[:5]:i for i,l in enumerate(F)}; ch=[]
lp=HERE+'/lines.txt'; LN=[l for l in open(lp).read().split('\n') if l]; cp=HERE+'/chosen.json'; CH=json.load(open(cp))
for k in only or P:
    q=f'{OUT}/f/{k}.pkl'
    if k in HAND or not os.path.exists(q): continue
    g,a,an=groups(k); allc=[1 for c in a for _ in range(c['n'])]; o=pickle.load(open(q,'rb')); dock={int(i) for l in LN if l.startswith(k+'|') and l.endswith('|dock') for i in l.split('|')[1].split(',')}
    B=[dict(b=list(map(float,b[:5])),n=0,who=collections.Counter(),old=i,mv=0) for i,b in enumerate(o['b'])]; A=[tuple(map(float,b[:2])) for b in o['anc']]; log=[]
    for c in a:
        H=hl(c['x'],c['y'],c['c'],c['L']); hit=sorted([(H.intersection(hl(b['b'][0],b['b'][1],b['b'][2],b['b'][4])).area/H.area,i) for i,b in enumerate(B)],reverse=True); hit=[h for h in hit if h[0]>.12]
        big=c['n']>=3 and c['L']>=180
        if not big and c['L']>=170 and (c['n']==2 or len(allc)<12): big=quay(k,g,c)<30
        if hit:
            b=B[hit[0][1]]; l,w=rel((b['b'][0],b['b'][1]),(c['x'],c['y'],c['c']))
            if big and b['n']==0 and (l>60 or w>16) and hit[0][1] not in dock:
                oth=[h for h in hit[1:] if h[1] not in dock and B[h[1]]['n']==0]
                for h in oth: B[h[1]]['out']=1
                if len(hit)-len(oth)==1: b['b']=[c['x'],c['y'],c['c'],0,max(b['b'][4],c['L'])]; b['mv']=1; log.append(f"moved {b['old']} {l:.0f}/{w:.0f} ({c['n']})")
            b['n']+=c['n']; b['who']+=c['who']; continue
        if not big: continue
        dq=quay(k,g,c)
        if dq>45 and not (c['n']>=10 and dq<90): an+=[(c['x'],c['y'])]*c['n']; continue
        B.append(dict(b=[c['x'],c['y'],c['c'],0,c['L']],n=c['n'],who=c['who'],old=None,mv=1)); log.append(f"new {c['x']:.0f},{c['y']:.0f},{c['c']:.0f} ({c['n']})")
    if 1:
        for i,b in enumerate(B):   # placed by eye, but ships lie a little farther along
            if b['mv'] or i in dock or b.get('out'): continue
            H=hl(b['b'][0],b['b'][1],b['b'][2],b['b'][4]); m=[c for c in a if c['n']>=3 and H.intersection(hl(c['x'],c['y'],c['c'],c['L'])).area>.5*H.area]
            if not m: continue
            c=max(m,key=lambda c:c['n']); l,w=rel((b['b'][0],b['b'][1]),(c['x'],c['y'],c['c']))
            if l>40 or w>9: b['b']=[c['x'],c['y'],c['c'],0,max(b['b'][4],c['L'])]; b['mv']=1; log.append(f"shifted {i} {l:.0f}/{w:.0f} ({c['n']})")
    for b in B:
        if b['mv']:
            b['b'],sh=off(k,g,b['b'])
            if sh>.5 and k!='FRLEH': b['out']=1; log.append(f'on land {sh:.0%}: {b["b"][0]:.0f},{b["b"][1]:.0f}')
    tot=sum(b['n'] for b in B); K=[b for i,b in enumerate(B) if b['old'] in dock or not (b.get('out') or (tot>=12 and b['n']==0))]
    dr=[b['old'] for b in B if b not in K]; 
    if dr: log.append(f'out {dr}')
    K.sort(key=lambda b:(b['old'] in dock,-b['n'])); K=[b for b in K if b['old'] not in dock][:9]+[b for b in K if b['old'] in dock]
    G_=[]
    for x,y in an:
        for g_ in G_:
            if math.hypot(x-g_[0][0],y-g_[0][1])<600: g_.append((x,y)); break
        else: G_.append([(x,y)])
    N=[(S.median(q[0] for q in g_),S.median(q[1] for q in g_)) for g_ in sorted(G_,key=lambda g:-len(g)) if len(g_)>=3][:4]; N=[n for i,n in enumerate(N) if all(math.hypot(n[0]-e[0],n[1]-e[1])>400 for e in N[:i])]
    newA=[n for n in N if min([math.hypot(n[0]-b[0],n[1]-b[1]) for b in A]+[9e9])>450 and quay(k,g,dict(x=n[0],y=n[1],c=0,L=60))>180]
    if newA: A=(A+newA)[:4]; log+=[f'anchor {x:.0f},{y:.0f}' for x,y in newA]
    order=[b['old'] for b in K]; same=order==list(range(len(o['b']))) and not any(b['mv'] for b in K)
    if not same: log.append('order '+str(order))
    # lines: each line at the berths that take a quarter or more of its calls
    tl=collections.Counter()
    for b in K: tl+=b['who']
    ll=[]; best=lambda s:max(range(len(K)),key=lambda j:(K[j]['who'][s],-j))
    if len([b for b in K if b['old'] not in dock])>1:
        for i,b in enumerate(K):
            if b['old'] in dock: continue
            w=[s for s,n in b['who'].most_common() if s!='?' and tl[s]>=3 and (best(s)==i or n/tl[s]>=.2 and i>best(s))][:7]
            if w: ll.append(f"{k}|{i}|{','.join(w)},*")
    dk=[i for i,b in enumerate(K) if b['old'] in dock]
    if dk: ll.append(f"{k}|{','.join(map(str,dk))}|dock")
    old=[l for l in LN if l.startswith(k+'|')]
    if ll!=old and (ll or not same): LN=[l for l in LN if not l.startswith(k+'|')]+ll; 
    if log: print(k,P[k][0]+':',tot,'calls;','; '.join(log))
    if same and not newA: continue
    e=(F[idx[k]].split('|')+['']*5)[:5] if k in idx else [k]+['']*4; ch.append(k)
    if not same:
        s=lambda b:f'!{b[0]:.0f},{b[1]:.0f},{b[2]%360:.0f},{b[4]:.0f}'+(f',{b[3]:.0f}' if b[3] else ''); e[1:3]=['-',';'.join(s(b['b']) for b in K)]; ops=[]
        for z in filter(None,e[4].split(';')):
            if z.startswith('tail='):
                i=int(z[5:].split(':')[0]); 
                if i in order and not K[order.index(i)]['mv']: ops.append('tail=%d:%s'%(order.index(i),z.split(':')[1]))
            else: ops.append(z)
        e[4]=';'.join(ops); c0=CH.pop(k,{}); c1={str(i):c0[str(b['old'])] for i,b in enumerate(K) if b['old'] is not None and not b['mv'] and str(b['old']) in c0}
        if c1: CH[k]=c1
    if newA: e[3]=';'.join('%d,%d'%b for b in A)
    l='|'.join(e).rstrip('|')
    if k in idx: F[idx[k]]=l
    else: idx[k]=len(F); F.append(l)
print(len(ch),'ports',len(LN),'lines')
if W: open(p,'w').write('\n'.join(F)+'\n'); open(lp,'w').write('\n'.join(LN)+'\n'); json.dump(CH,open(cp,'w')); print('now final.py, turn.py and check.py for:',' '.join(ch))
