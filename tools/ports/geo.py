"""Water of a port as a grid, in meters around its place."""
from shapely import union_all
from lib import *
import numpy as np
from shapely import wkb; from shapely.geometry import box,Point,LineString
from shapely.affinity import affine_transform
from rasterio.features import rasterize; from rasterio.transform import from_origin
from scipy.ndimage import distance_transform_edt as edt,label,uniform_filter1d
KM=111200.
class G:
    """Local meters around a place: x east, y north."""
    def __init__(s,la,lo): s.la,s.lo=la,lo; s.m=math.cos(math.radians(la))
    def xy(s,la,lo): return (lo-s.lo)*KM*s.m,(la-s.la)*KM
    def ll(s,x,y): return s.la+y/KM,s.lo+x/KM/s.m
    def geom(s,g): return affine_transform(g,[KM*s.m,0,0,KM,-s.lo*KM*s.m,-s.la*KM])
SKIP={'swimming_pool','reflecting_pool','fountain','wastewater','pond','fish_pass','ditch','drain','stream','basin'}
def load(k):
    d=pickle.load(open(f'{D}/{k}.pkl','rb')); fn=f'{D}/{k}.x.pkl'; x=pickle.load(open(fn,'rb')) if os.path.exists(fn) else dict(reef=[],ferry=[],name=[],mark=[])
    return d,x
class Map:
    """Water of a port as a grid. Row 0 is the north. a: 1 is water; reef: 1 is shallow."""
    def __init__(s,k,g,x0,y0,x1,y1,res,d,x,thin=False):
        s.g,s.res,s.x0,s.y1=g,res,x0,y1; s.w,s.h=int(round((x1-x0)/res)),int(round((y1-y0)/res)); T=from_origin(x0,y1,res,res); s.T=T
        a_,b_=g.ll(x0,y0); c_,e_=g.ll(x1,y1); bb=box(b_,a_,e_,c_)
        def ras(gs,all=False):
            gs=[q for q in gs if not q.is_empty]
            return rasterize(gs,(s.h,s.w),transform=T,fill=0,default_value=1,dtype='uint8',all_touched=all) if gs else np.zeros((s.h,s.w),'uint8')
        def cut(gs):
            for q in gs:
                q=wkb.loads(q)
                if q.intersects(bb): yield g.geom(q)
        wb=box(x0-50,y0-50,x1+50,y1+50); W_=([q.intersection(wb) for q in cut(r[3] for r in d['w'] if r[0] not in SKIP and r[1]!='physical')])
        if thin:   # walls narrower than a cell count too
            nb=box(max(x0,-9000)+res,max(y0,-9000)+res,min(x1,9000)-res,min(y1,9000)-res)   # only near the port, else it takes minutes
            s.a=ras(W_); near=[v for v in (q.intersection(nb) if not nb.contains(q) else q for q in W_) if v.area>4000]
            if near:
                u=union_all(np.array([v.simplify(1).buffer(0) for v in near]),grid_size=.5); e=u.boundary.intersection(nb.buffer(-res)); s.a[ras([e],True)==1]=0
        else: s.a=ras(W_)
        s.solid=[(c,q) for c,n,z in ((r[0],r[2],r[3]) for r in d['i']) if c in('pier','quay','breakwater','groyne') for q in cut([z]) if q.geom_type!='Point']
        s.s=ras([q if q.geom_type.endswith('Polygon') else q.buffer(max(res*.7,4 if c in('pier','quay') else 7)) for c,q in s.solid],thin); s.a[s.s==1]=0
        s.reef=ras([q if q.geom_type.endswith('Polygon') else q.buffer(max(res,30)) for q in cut(z for c,z in x['reef'] if c in('reef','shoal','rock','islet'))],True)
    def rc(s,x,y): return int((s.y1-y)/s.res),int((x-s.x0)/s.res)
    def xy(s,r,c): return s.x0+(c+.5)*s.res,s.y1-(r+.5)*s.res
def hull(x,y,h,L,B):
    a=math.radians(h); u=(math.sin(a),math.cos(a)); v=(u[1],-u[0])
    from shapely.geometry import Polygon
    return Polygon([(x+u[0]*i*L/2+v[0]*j*B/2,y+u[1]*i*L/2+v[1]*j*B/2) for i,j in((1,-1),(1,1),(-1,1),(-1,-1))])
