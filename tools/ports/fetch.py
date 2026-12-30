"""Water, piers, quays and breakwaters around ports, from OpenStreetMap by way of Overture Maps: python3 fetch.py CODES"""
import time,concurrent.futures as cf,sys
from lib import *
import pyarrow.dataset as ds,pyarrow.compute as pc,pyarrow.fs as fs
from shapely import wkb; from shapely.geometry import box
s3=fs.S3FileSystem(anonymous=True,region='us-west-2')
def cat(th,ty):
    d=ds.dataset(f'overturemaps-us-west-2/release/{RELEASE}/theme={th}/type={ty}/',filesystem=s3,format='parquet')
    with cf.ThreadPoolExecutor(16) as x: list(x.map(lambda f:f.ensure_complete_metadata(),d.get_fragments()))
    return d
DS={'w':cat('base','water'),'i':cat('base','infrastructure')}
print('ready',flush=True)
def one(k):
    fn=f'{D}/{k}.pkl'
    if os.path.exists(fn): return k,'have'
    n,la,lo=P[k]; m=math.cos(math.radians(la)); out={}
    for t,r in (('w',60),('i',12)):   # km around the port
        a,b,c,e=lo-r/111.2/m,la-r/111.2,lo+r/111.2/m,la+r/111.2; bb=box(a,b,c,e)
        f=(pc.field('bbox','xmin')<c)&(pc.field('bbox','xmax')>a)&(pc.field('bbox','ymin')<e)&(pc.field('bbox','ymax')>b)
        if t=='i': f=f&pc.field('class').isin(['pier','quay','breakwater','groyne','mooring','bollard'])
        cols=['geometry','subtype','class','names']; g=[]
        for z in range(3):
            try: tb=DS[t].to_table(columns=cols,filter=f); break
            except Exception as x: err=x; time.sleep(2)
        else: return k,str(err)
        for q in tb.to_pylist():
            s=wkb.loads(q['geometry']); 
            if t=='w' and not s.geom_type.endswith('Polygon'): continue
            if not s.is_valid: s=s.buffer(0)
            if t=='w': s=s.intersection(bb)
            if s.is_empty: continue
            g.append((q['class'],q['subtype'],(q['names'] or {}).get('primary'),wkb.dumps(s)))
        out[t]=g
    pickle.dump(out,open(fn+'~','wb')); os.rename(fn+'~',fn); return k,(len(out['w']),len(out['i']))
t=time.time(); ks=sys.argv[1:] or list(P)
with cf.ThreadPoolExecutor(8) as x:
    for i,(k,r) in enumerate(x.map(one,ks)): print(i,k,r,round(time.time()-t),flush=True)
