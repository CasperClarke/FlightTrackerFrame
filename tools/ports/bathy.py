"""Depths of 10 and 50 m around all ports, once: python3 bathy.py"""
from geo import *
import pyarrow.dataset as ds,pyarrow.compute as pc,pyarrow.fs as fs,concurrent.futures as cf
s3=fs.S3FileSystem(anonymous=True,region='us-west-2'); F=pc.field
d=ds.dataset(f'overturemaps-us-west-2/release/{RELEASE}/theme=base/type=bathymetry/',filesystem=s3,format='parquet')
t=d.to_table(columns=['depth','bbox','geometry'],filter=F('depth').isin([10,50])); B=t['bbox'].to_pylist(); X=np.array([(b['xmin'],b['ymin'],b['xmax'],b['ymax']) for b in B]); dp=t['depth'].to_pylist(); gm=t['geometry']
print(len(dp),flush=True); out={}
for k,(n,la,lo) in P.items():
    r=130/111.2; m=math.cos(math.radians(la)); a,b,c,e=lo-r/m,la-r,lo+r/m,la+r; bb=box(a,b,c,e)
    q=[]
    for i in np.where((X[:,0]<c)&(X[:,2]>a)&(X[:,1]<e)&(X[:,3]>b))[0]:
        g=wkb.loads(gm[int(i)].as_py()); g=g if g.is_valid else g.buffer(0); g=g.intersection(bb)
        if not g.is_empty: q.append((dp[i],wkb.dumps(g)))
    out[k]=q
pickle.dump(out,open(D+'/bathy.pk','wb')); print('done')
