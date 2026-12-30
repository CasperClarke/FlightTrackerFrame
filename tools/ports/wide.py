"""Any part of a port as chosen: python3 wide.py OUT.png COLUMNS CODE,R,x,y ... shows R meters each way around x,y, in meters east and north of the port"""
from port import *
import sys
def f(a):
    k,R,cx,cy=a; g=G(*P[k][1:]); r=pickle.load(open(f'{OUT}/r/{k}.pkl','rb'))
    d,x=load(k); o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')) if os.path.exists(f'{OUT}/f/{k}.pkl') else dict(b=[],t=[])
    return draw(k,W=480,R=R,tracks=[(q,'red') for q in o['t'] if q],boxes=[(hull(*b[:3],b[4],34),'blue',str(i)) for i,b in enumerate(o['b'])],names=r['N'][:12],g=g,center=(cx,cy),label='R%d c%d,%d'%(R,cx,cy))
if __name__=='__main__':
    q=[]
    for s in sys.argv[3:]:
        p=s.split(','); q.append((p[0],float(p[1]),float(p[2]),float(p[3])))
    with cf.ProcessPoolExecutor(2) as e: sheet(list(e.map(f,q)),sys.argv[1],int(sys.argv[2]))
