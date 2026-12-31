"""Ways into port along the channel real ships took, from the minute tracks tempo.py saved.

python3 channels.py FOLDER                 how far real ships pass from our ways, port by port, the farthest first
python3 channels.py FOLDER write [CODES]   puts head= into fixes.txt where the usual real track is far from ours and the ships agree with each other;
                                           then final.py, turn.py and opt.py for these ports, and look at each

Off an open coast ships come from all sides. There no way is right for all, and nothing is written. Ports with two harbors (St. Thomas), locks and
berths behind each other need way=, tail= or lane= by hand."""
import collections,glob,math,os,re,statistics as S,sys
from shapely.geometry import LineString
from lib import P,LEAVE; from tempo import saved,calls
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))+'/../liveries')
from ship_tracks import TRACKS
HERE=os.path.dirname(os.path.abspath(__file__))
def xy(k,la,lo): return (lo-P[k][2])*111200*math.cos(math.radians(P[k][1])),(la-P[k][1])*111200
T=collections.defaultdict(list)
for l in TRACKS.strip().split('\n'):
    f=l.split('|')
    if len(f)>2 and f[0] in P: T[f[0]].append([xy(f[0],*map(float,q.split(','))) for q in f[2].split(' ')])
def seg(p,t):
    b=9e9
    for a,c in zip(t,t[1:]):
        dx,dy=c[0]-a[0],c[1]-a[1]; s=dx*dx+dy*dy or 1; z=max(0,min(1,((p[0]-a[0])*dx+(p[1]-a[1])*dy)/s)); b=min(b,math.hypot(a[0]+dx*z-p[0],a[1]+dy*z-p[1]))
    return b
def real(to):
    """{port: [(berth, the way in, the way out, both from the sea on)]}, points (x, y, knots, time) in meters from the port"""
    I=collections.defaultdict(list)
    for f in sorted(glob.glob(to+'/*-*.json')):
        p=saved(f); c=max(calls(p),key=lambda c:(abs(c[0]-int(os.path.basename(f)[:-5].split('-')[1]))<1800,c[1]-c[0]),default=None)
        if not c: continue
        at=[z for z in p if c[0]<=z[0]<=c[1]]; lo,la=S.median(z[1][0] for z in at),S.median(z[1][1] for z in at)
        n=min((math.hypot(*xy(k,la,lo)),k) for k in T); k=n[1]
        if n[0]>9500: continue
        g=lambda z:[(*xy(k,q[1][1],q[1][0]),q[2],q[0]) for q in z]
        I[k].append((xy(k,la,lo),g([z for z in p if z[0]<=c[0]+60]),g([z for z in p if z[0]>=c[1]-60])[::-1]))
    return I
def tracks(cs):
    """From the last time 10 km off to 900 m before the berth, where the track has no long gap."""
    C=[]
    for at,i_,o_ in cs:
        for z in(i_,o_):
            z=[q for q in z if q[2]>.8]; d=[math.hypot(q[0]-at[0],q[1]-at[1]) for q in z]; i=max([j for j,e in enumerate(d) if e>10000],default=0)
            p=[q[:2] for q,e in zip(z[i:],d[i:]) if e>900]; t=[q[3] for q in z[i:]]
            if len(p)<5 or max(d[i:])<5000 or max(abs(b-a) for a,b in zip(t,t[1:]))>1500: continue
            C.append((p,at,max(math.hypot(a[0]-b[0],a[1]-b[1]) for a,b in zip(p,p[1:]))))
    return C
def usual(k,cs):
    """The track nearest to all others; how far apart they are; how far our way is from it."""
    C=tracks(cs)
    if not C: return None
    d=lambda a,b:S.median(seg(q,b[0]) for q in a[0])
    s=[(S.median([d(a,b)+d(b,a) for b in C if b is not a] or [0])+max(0,a[2]-900)*.3,i) for i,a in enumerate(C)]; b=C[min(s)[1]]
    near=min(T[k],key=lambda t:math.hypot(t[-1][0]-b[1][0],t[-1][1]-b[1][1])); return b[0],min(s)[0],S.median(seg(q,near) for q in b[0]),b[2],len(C)
if __name__=='__main__':
    to,W=sys.argv[1],'write' in sys.argv; only=[a for a in sys.argv[2:] if a.isupper()]; f_=HERE+'/fixes.txt'; F=[l for l in open(f_).read().split('\n') if l]; ix={l[:5]:i for i,l in enumerate(F)}; R=[]
    for k,cs in real(to).items():
        if only and k not in only: continue
        u=usual(k,cs)
        if u: R.append((u[2],k,u))
    for was,k,(p,apart,_,gap,n) in sorted(R,key=lambda r:-r[0]):
        ok=was>350 and apart<.5*was and gap<2650 and k not in LEAVE; print('%s %-24s ours %5d m off, %d tracks %5d m apart%s'%(k,P[k][0],was,n,apart,'  <- worth it' if ok else ''))
        if not(W and ok): continue
        h='head='+' '.join('%.0f,%.0f'%q for q in LineString(p).simplify(45).coords); e=F[ix[k]].split('|') if k in ix else [k]; e+=['']*(5-len(e))
        e[4]=';'.join([o for o in e[4].split(';') if o and not o.startswith(('head=','start=','via=','rn='))]+[h])
        if k in ix: F[ix[k]]='|'.join(e)
        else: ix[k]=len(F); F.append('|'.join(e))
    if W: open(f_,'w').write('\n'.join(F)+'\n')
