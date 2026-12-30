"""Reefs, names of terminals and sea marks around ports: python3 extra.py CODES"""
import time,concurrent.futures as cf,re
from lib import *
import pyarrow.dataset as ds,pyarrow.compute as pc,pyarrow.fs as fs
from shapely import wkb
s3=fs.S3FileSystem(anonymous=True,region='us-west-2')
def cat(th,ty):
    d=ds.dataset(f'overturemaps-us-west-2/release/{RELEASE}/theme={th}/type={ty}/',filesystem=s3,format='parquet')
    with cf.ThreadPoolExecutor(16) as x: list(x.map(lambda f:f.ensure_complete_metadata(),d.get_fragments()))
    return d
L,S,I,PL,W=cat('base','land'),cat('transportation','segment'),cat('base','infrastructure'),cat('places','place'),cat('base','water'); print('ready',flush=True)
F=pc.field; RX=r'(?i)cruise|crucero|croisi|kreuzfahrt|crocier|cruzeiro|kruvaziyer|passenger (terminal|ship)|passagier|passagers|pasajeros|passageiros|passeggeri|ocean terminal|客运|邮轮|郵輪|客船|国際.*ターミナル|크루즈|international passenger'
def bb(la,lo,r):
    m=math.cos(math.radians(la)); a,b,c,e=lo-r/111.2/m,la-r/111.2,lo+r/111.2/m,la+r/111.2
    return (F('bbox','xmin')<c)&(F('bbox','xmax')>a)&(F('bbox','ymin')<e)&(F('bbox','ymax')>b)
def one(k):
    fn=f'{D}/{k}.x.pkl'
    if os.path.exists(fn): return k,'have'
    n,la,lo=P[k]; o={}
    try:
        o['reef']=[(r['class'],r['geometry']) for r in L.to_table(columns=['class','geometry'],filter=bb(la,lo,40)&F('class').isin(['reef','shoal','rock','stone','bare_rock','islet'])).to_pylist()]
        o['ferry']=[((r['names'] or {}).get('primary'),r['geometry']) for r in S.to_table(columns=['names','geometry'],filter=bb(la,lo,60)&(F('subtype')=='water')).to_pylist()]
        nm=pc.match_substring_regex(F('names','primary'),RX)
        o['name']=[(r['names']['primary'],'infra '+r['class'],r['geometry']) for r in I.to_table(columns=['names','class','geometry'],filter=bb(la,lo,8)&nm).to_pylist()]+[(r['names']['primary'],'place',r['geometry']) for r in PL.to_table(columns=['names','geometry'],filter=bb(la,lo,8)&nm).to_pylist()]
        sm=[]
        for DSX in (I,W):
            for r in DSX.to_table(columns=['names','class','source_tags','geometry'],filter=bb(la,lo,25)&~F('class').isin(['street_lamp','fire_hydrant','bench','crossing','parking','kerb','gate','fence','waste_basket','bridge','bus_stop','wall','ditch','drain','stream'])).to_pylist():
                t=dict(r['source_tags'] or [])
                if any(x.startswith('seamark') for x in t) or 'cruise' in str(t).lower(): sm.append((t,r['class'],r['geometry']))
        o['mark']=sm
    except Exception as e: return k,repr(e)[:300]
    pickle.dump(o,open(fn,'wb')); return k,{a:len(b) for a,b in o.items()}
t=time.time(); ks=sys.argv[1:] or list(P)
with cf.ThreadPoolExecutor(8) as x:
    for i,(k,r) in enumerate(x.map(one,ks)): print(i,k,r,round(time.time()-t),flush=True)
