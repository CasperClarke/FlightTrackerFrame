"""The way from the open sea to beside a berth, over the water of the map, well clear of land."""
from geo import *
from skimage.graph import MCP_Geometric
from scipy.ndimage import binary_dilation
S=np.unpackbits(np.fromfile(R+'/tools/liveries/sea.bin','uint8')).reshape(580,1440)   # 1 is land
_l,_n=label(1-np.pad(S,((0,0),(1,1)),mode='wrap'),np.ones((3,3))); _c=np.bincount(_l.ravel()); _c[0]=0; OPEN=(_l==_c.argmax())[:,1:-1]
def seaopen(la,lo): return OPEN[int((80-la)*4),int((lo+180)*4)%1440]
BATHY=None; RN=None   # RN: how far from the berth the fine map begins
def cost(M,clear,depth=None):
    d=edt(np.pad(M.a,1,constant_values=1))[1:-1,1:-1]*M.res
    c=1+6*np.exp(-d/clear)+1.5*np.exp(-d/(clear*4)); c=np.where(M.reef==1,c*6,c)
    if depth is not None: c=np.where(depth==0,c*1.7,c)
    return np.where(M.a==1,c,-1.),d
def deep(k,M,g):
    global BATHY
    if BATHY is None: BATHY=pickle.load(open(D+'/bathy.pk','rb'))
    gs=[g.geom(wkb.loads(z)) for dd,z in BATHY[k] if dd==10]
    return rasterize(gs,(M.h,M.w),transform=M.T,fill=0,default_value=1,dtype='uint8') if gs else None
def simplify(M,d,path,clear,keep=()):
    """Corners only, never nearer to land than the way itself or the clearance."""
    D_=np.array([d[q] for q in path]); pa=np.array(path); out=[0]; at=0; last=len(path)-1; keep=sorted(set(keep)|{last})
    def ok(i,j):
        n=int(np.abs(pa[i]-pa[j]).max()*2+1); t=np.arange(n+1)/n; q=np.rint(pa[i]+(pa[j]-pa[i])*t[:,None]).astype(int)
        return d[q[:,0],q[:,1]].min()>=min(clear*1.6,.9*D_[i:j+1].min())
    while at<last:
        end=min(q for q in keep if q>at); lo,hi=at+1,end
        if ok(at,end): lo=end
        else:
            st=max(1,(end-at)//200); lo=at+1
            for q in range(end,at,-st):
                if ok(at,q): lo=q; break
        at=lo; out.append(at)
    return out
def outer(k,g,d,x,near,start=None,via=(),radius=(25,58),clear=150,thin=True):
    """From the open sea to the water at near (x,y): list of (x,y), sea first; or None"""
    for R_ in radius:
        r=R_*1000/1000; r=max(25,r); M=Map(k,g,-R_*1000,-R_*1000,R_*1000,R_*1000,r,d,x,thin); dp=deep(k,M,g); c,ds_=cost(M,clear,dp)
        q=M.rc(*near)
        if M.a[q]==0:
            w=np.argwhere(M.a[max(0,q[0]-20):q[0]+21,max(0,q[1]-20):q[1]+21]==1)
            if not len(w): return None,'dry'
            w=w+[max(0,q[0]-20),max(0,q[1]-20)]; q=tuple(w[np.argmin(np.hypot(w[:,0]-q[0],w[:,1]-q[1]))])
        if start or via:
            pts=[start] if start else []; pts+=list(via); cells=[M.rc(*g.xy(*p)) for p in pts]
            if not all(0<=a<M.h and 0<=b<M.w for a,b in cells): continue
            for i,z in enumerate(cells):   # to the middle of the water there
                n=int(1200/r); a0,b0=max(0,z[0]-n),max(0,z[1]-n); w=ds_[a0:z[0]+n+1,b0:z[1]+n+1]*(M.a[a0:z[0]+n+1,b0:z[1]+n+1]==1); yy,xx=np.indices(w.shape); far=np.hypot(yy+a0-z[0],xx+b0-z[1])*r
                if w.max()<=0: return None,'point on land'
                if ds_[z]<400 or M.a[z]==0: j=np.unravel_index(np.argmax(np.minimum(w,500)-far*.3*(w>0)-9e9*(w<=0)),w.shape); cells[i]=(j[0]+a0,j[1]+b0)
        mcp=MCP_Geometric(c)
        if start:
            path=[]; keep=[]; cells.append(q)
            for a,b in zip(cells,cells[1:]):
                mm=MCP_Geometric(c); C,_=mm.find_costs([a],[b])
                if not np.isfinite(C[b]): return None,'no way'
                path+=mm.traceback(b)[1 if path else 0:]; keep.append(len(path)-1)
        else:
            C,_=mcp.find_costs([q]); st=20
            best=None; rr,cc=np.where((ds_[::st,::st]>=2500)&np.isfinite(C[::st,::st])); 
            for a,b in zip(rr*st,cc*st):
                X,Y=M.xy(a,b); 
                if math.hypot(X,Y)<9000: continue
                if dp is not None and dp[a,b]==0 and dp.any(): e=C[a,b]*1.5
                else: e=C[a,b]
                if best is None or e<best[0]:
                    if seaopen(*g.ll(X,Y)): best=(e,a,b)
            if best is None: continue
            path=mcp.traceback((best[1],best[2]))[::-1]; keep=[]
        ix=simplify(M,ds_,path,clear*2,keep); return [M.xy(*path[i]) for i in ix],'%d km, nearest %d m'%(R_,min(ds_[p] for p in path[:-40] or path))
    return None,'no open sea'
def solidside(sd,h):  # which way the free water lies from the hull's middle: unit vector
    a=math.radians(h); v=(math.cos(a),-math.sin(a)); return (-v[0]*sd,-v[1]*sd)
def inner(k,g,d,x,trunk,berths,clear=80,off=(95,75,60,45,35),thin=True,ends=None):
    """trunk from outer; berths: [(x,y,course,side)]. One list of points per berth, sea first, ending beside it."""
    cx=np.mean([b[0] for b in berths]); cy=np.mean([b[1] for b in berths]); sp=max(math.hypot(b[0]-cx,b[1]-cy) for b in berths); Rn=RN or max(4200,sp+2500)
    # cut the trunk where it comes within Rn-600
    cut=[]; end=None
    for i,p in enumerate(trunk):
        if math.hypot(p[0]-cx,p[1]-cy)<Rn-600 or i==len(trunk)-1:
            if i==0: end=p; break
            a=trunk[i-1]; lo,hi=0,1
            for _ in range(30):
                t=(lo+hi)/2; q=(a[0]+(p[0]-a[0])*t,a[1]+(p[1]-a[1])*t)
                if math.hypot(q[0]-cx,q[1]-cy)<Rn-600: hi=t
                else: lo=t
            end=q; break
        cut.append(p)
    M=Map(k,g,cx-Rn,cy-Rn,cx+Rn,cy+Rn,8,d,x,thin); c,ds_=cost(M,clear); s=M.rc(*end)
    if M.a[s]==0:
        w=np.argwhere(M.a==1); s=tuple(w[np.argmin(np.hypot(w[:,0]-s[0],w[:,1]-s[1]))])
    mc=MCP_Geometric(c); C,_=mc.find_costs([s]); out=[]
    for n_,(bx,by,h,sd) in enumerate(berths):
        f=solidside(sd,h); best=None; E_=(ends or {}).get(n_,'side')   # side: beside the ship; near: closer beside it; +/-: off the bow or the stern, for a slip
        for o in {'side':off,'near':(45,35,28)}.get(E_,()):
            e=(bx+f[0]*o,by+f[1]*o); q=M.rc(*e)
            if M.a[q] and np.isfinite(C[q]) and ds_[q]>=min(o-10,60): best=(e,q); break
        if best is None:   # a slip: end off its mouth, in line with the berth
            u=(math.sin(math.radians(h)),math.cos(math.radians(h))); e_=[]
            for s_ in {'+':(1,),'-':(-1,)}.get(E_,(1,-1)):
                for o in(200,240,290,350,420):
                    e=(bx+u[0]*s_*o,by+u[1]*s_*o); q=M.rc(*e)
                    if M.a[q] and np.isfinite(C[q]) and ds_[q]>=45: e_.append((C[q],e,q)); break
            if e_: best=min(e_)[1:]
        if best is None: out.append(None); continue
        path=mc.traceback(best[1]); ix=simplify(M,ds_,path,clear); pts=[M.xy(*path[i]) for i in ix]; pts[-1]=best[0]
        out.append(cut+pts)
    return out,M,ds_
