"""Finds berths and ways for ports: python3 all.py CODES. Writes r/CODE.pkl; look at them with rev.py."""
from port import *
def one(k):
    try: g,r=port(k)
    except Exception as e: r=dict(k=k,b=[],t=[],msg='error '+repr(e)[:200],N=[])
    pickle.dump(r,open(f'{OUT}/r/{k}.pkl','wb')); return k,len(r['b']),[len(t) if t else 0 for t in r['t']],r['msg']
if __name__=='__main__':
    os.makedirs(OUT+'/r',exist_ok=True); from ship_berths import BERTHS
    have={l.split('|')[0] for l in BERTHS.strip().split('\n')}; ks=sys.argv[1:] or [k for k in P if k not in have]
    with cf.ProcessPoolExecutor(4) as p:
        for r in p.map(one,ks): print(*r,flush=True)
