"""Vector check of f/CODE.pkl: ribbon of the way and the hull at the berth against land and piers. Also cruise ships really seen."""
from final import *
import shapely
from shapely import union_all,LineString,box
SHIP=json.load(open(OUT+'/seen.json'))
def chk(k):
    o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')); g=G(*P[k][1:]); d,x=load(k); out=[]
    ts=[t for t in o['t'] if t]
    if not ts: return k,['no track']
    al=[p for t in ts for p in t]; X=[p[0] for p in al]; Y=[p[1] for p in al]; W=box(min(X)-600,min(Y)-600,max(X)+600,max(Y)+600)
    ws=[]; so=[]
    for r in d['w']:
        if r[0] in SKIP or r[1]=='physical': continue
        q=wkb.loads(r[3])
        q=g.geom(q)
        if q.intersects(W): ws.append(q.intersection(W))
    for r in d['i']:
        if r[0] in('pier','quay','breakwater','groyne'):
            q=g.geom(wkb.loads(r[3]))
            if q.geom_type!='Point' and q.intersects(W): so.append(q)
    u=union_all(np.array(ws),grid_size=.5); shapely.prepare(u); S_=union_all(np.array(so)) if so else box(0,0,0,0)
    n=len(o['b'])
    for i,t in enumerate(o['t']):
        if t is None: out.append('%d no way'%i); continue
        l=LineString(t); rb=l.buffer(23,cap_style='flat')
        a=rb.difference(u).area; b=rb.intersection(S_).area
        if a>150: out.append('%d way on land %d m2 at %d,%d'%(i,a,*rb.difference(u).centroid.coords[0]))
        if b>100: out.append('%d way on pier %d m2 at %d,%d'%(i,b,*rb.intersection(S_).centroid.coords[0]))
        if len(t)>2:
            for a_,b_,c_ in zip(t,t[1:],t[2:]):
                h1=math.atan2(b_[0]-a_[0],b_[1]-a_[1]);h2=math.atan2(c_[0]-b_[0],c_[1]-b_[1]); dh=abs((h2-h1+math.pi)%(2*math.pi)-math.pi)
                if dh>math.radians(120): out.append('%d sharp turn %d at %d,%d'%(i,math.degrees(dh),*b_))
    for i,b in enumerate(o['b']):
        H=hull(b[0],b[1],b[2],b[4],34); a=H.difference(u).area; c=H.intersection(S_).area
        if a>.06*H.area: out.append('%d hull on land %d%%'%(i,100*a/H.area))
        if c>.08*H.area: out.append('%d hull on pier %d%%'%(i,100*c/H.area))
    return k,out
if __name__=='__main__':
    ks=sys.argv[1:] or [f[:-4] for f in sorted(os.listdir(OUT+'/f'))]
    with cf.ProcessPoolExecutor(4 if len(sys.argv)<3 or 1 else 1) as p:
        for k,o in p.map(chk,ks):
            if o: print(k,P[k][0],'|','; '.join(o),flush=True)
