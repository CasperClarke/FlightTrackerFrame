"""Turning basins: for each berth the nearest open water on its way where a ship of 345 m has room all round. Writes b/CODE.pkl: [(x,y,[berths])]"""
from final import *
from scipy.ndimage import distance_transform_edt as edt_
NEED=205
def along(t,q):
    L=0;best=(9e9,0)
    for a,b in zip(t,t[1:]):
        dx,dy=b[0]-a[0],b[1]-a[1]; s=math.hypot(dx,dy); k=0 if s==0 else max(0,min(1,((q[0]-a[0])*dx+(q[1]-a[1])*dy)/s/s)); e=math.hypot(a[0]+dx*k-q[0],a[1]+dy*k-q[1])
        if e<best[0]: best=(e,L+s*k)
        L+=s
    return best+(L,)
def at(t,km):
    for a,b in zip(t,t[1:]):
        s=math.hypot(b[0]-a[0],b[1]-a[1])
        if km<=s: k=max(0,km/s) if s else 0; return (a[0]+(b[0]-a[0])*k,a[1]+(b[1]-a[1])*k)
        km-=s
    return t[-1]
def turnat(k,need=NEED,skip=()):
    o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')); B=[(i,b,t) for i,(b,t) in enumerate(zip(o['b'],o['t'])) if t]
    if not B: return k,[],len(o['b'])
    g=G(*P[k][1:]); d,x=load(k); cx=np.mean([b[0] for _,b,_ in B]); cy=np.mean([b[1] for _,b,_ in B]); sp=max(math.hypot(b[0]-cx,b[1]-cy) for _,b,_ in B); R_=sp+3600
    M=Map(k,g,cx-R_,cy-R_,cx+R_,cy+R_,8 if R_<7000 else 12,d,x,True); D1=edt_(np.pad(M.a,1,constant_values=1))[1:-1,1:-1]*M.res
    s=M.a.copy(); s[rasterize([hull(b[0],b[1],b[2],b[4],34) for b in o['b']],(M.h,M.w),transform=M.T,fill=0,default_value=1,dtype='uint8')==1]=0; D2=edt_(np.pad(s,1,constant_values=1))[1:-1,1:-1]*M.res; D2=D2 if k in ("BMBDA","HNRTB") else np.where(M.reef==1,0,D2)
    st=max(1,int(40/M.res)); rr,cc=np.where(D2[::st,::st]>=need); C=[(M.xy(a*st,b*st),D2[a*st,b*st]) for a,b in zip(rr,cc)]
    C=[c for c in C if all(math.hypot(c[0][0]-q[0],c[0][1]-q[1])>250 for q in skip)]
    def clear(p,q,lim):
        n=int(math.hypot(q[0]-p[0],q[1]-p[1])/M.res)+2
        for i in range(n+1):
            z=M.rc(p[0]+(q[0]-p[0])*i/n,p[1]+(q[1]-p[1])*i/n)
            if not(0<=z[0]<M.h and 0<=z[1]<M.w) or D1[z]<lim: return False
        return True
    opt={}
    for i,b,t in B:
        q=[]
        for (X,Y),w in C:
            if math.hypot(X-b[0],Y-b[1])>3400: continue
            lat,go,L=along(t,(X,Y)); back=L-go
            if lat>700 or back>3300 : continue
            q.append((back+2.2*lat-.6*min(w,350)+(300 if back<150 else 0),X,Y,go,L))
        q.sort(); ok=[]
        for c in q[:1500]:
            _,X,Y,go,L=c; p=at(t,max(0,go-400)); e=at(t,go+400) if go+400<L else t[-1]
            if clear(p,(X,Y),45) and clear((X,Y),e,min(45,max(20,30 if e!=t[-1] else 20))):
                ok.append((c[0],X,Y))
                if len(ok)>=250: break
        if ok: opt[i]=ok
    out=[]; left=set(opt)
    while left:
        best=None
        for i in left:
            for c,X,Y in opt[i][:60]:
                m=[]; tot=0
                for j in left:
                    z=[q[0] for q in opt[j] if math.hypot(q[1]-X,q[2]-Y)<1]
                    if z and z[0]<opt[j][0][0]+500: m.append(j); tot+=z[0]-opt[j][0][0]
                e=(-len(m),tot)
                if best is None or e<best[0]: best=(e,X,Y,m)
        out.append((best[1],best[2],sorted(best[3]))); left-=set(best[3])
    return k,out,len(B)
def one_(k):
    try: r=turnat(k)
    except Exception as e: return k,repr(e),0
    pickle.dump(r[1],open(f'{OUT}/b/{k}.pkl','wb')); return r
if __name__=='__main__':
    os.makedirs(OUT+'/b',exist_ok=True); ks=sys.argv[1:] or [f[:-4] for f in sorted(os.listdir(OUT+'/f')) if not os.path.exists(OUT+'/b/'+f)]
    with cf.ProcessPoolExecutor(4) as p:
        for k,o,n in p.map(one_,ks): print(k,n,o if isinstance(o,str) else [(round(a),round(b),c) for a,b,c in o],flush=True)
