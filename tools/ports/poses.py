"""Draws a ship at every place of its way: python3 poses.py OUT.png "CODE,berth,in,course CODE,berth,out,course", as the lines of turns.txt begin"""
from hullway import *
def f(a):
    k,i,ls=a; o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')); idx=[j for j,t in enumerate(o['t'][:len(o['b'])]) if t]; b=o['b'][idx[int(i)]]; g=G(*P[k][1:]); bx=[(hull(*b[:3],b[4],34),'#0a0','')]; tr=[]
    for l in ls:
        t=l.split('|')[1]
        A=[tuple(map(float,q.split(','))) for q in t.split()]; pts=[(*g.xy(p[0],p[1]),p[2]) for p in A]; last=None
        for p in pts:
            if math.hypot(p[0]-b[0],p[1]-b[1])>1300: continue
            if last is None or math.hypot(p[0]-last[0],p[1]-last[1])+abs((p[2]-last[2]+180)%360-180)*2>60: bx.append((hull(p[0],p[1],p[2],300,42),'#b00','')); last=p
    return draw(k,W=480,R=700,center=b[:2],boxes=bx,label=f'{i}',g=g)
if __name__=='__main__':
    import shutil
    L=open(sys.argv[3] if len(sys.argv)>3 else OUT+'/turns.txt').read().split('\n'); J=[]
    for s in sys.argv[2].split():
        k,i,w,h=s.split(','); J.append((k,i,[l for l in L if l.startswith(f'{k} {i} {w} {h}|')]))
    sheet([f(j) for j in J],sys.argv[1],4)
