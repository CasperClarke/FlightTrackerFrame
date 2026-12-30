"""Ways that go through a ship at another berth of the same port: python3 cross.py [CODES]"""
from final import *
from shapely.geometry import LineString
def f(k):
    o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')); n=len(o['b']); r=[]
    for i,t in enumerate(o['t']):
        if not t or len(t)<2: continue
        w=LineString(t).buffer(20,cap_style='flat')
        for j,b in enumerate(o['b']):
            if i==j: continue
            H=hull(b[0],b[1],b[2],min(b[4],320),38); a=w.intersection(H).area/H.area
            if a>.12: r.append((i,j,round(a*100)))
    return k,r
if __name__=='__main__':
    with cf.ProcessPoolExecutor(4) as p:
        N=0
        for k,r in p.map(f,sys.argv[1:] or [q[:-4] for q in sorted(os.listdir(OUT+'/f'))]):
            if r: N+=1; print(k,P[k][0],r)
        print(N,'ports')
