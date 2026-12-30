"""Does any part of a ship touch land or a pier on its way in or out? From turns.txt, which `look.sh ways` writes.
345 x 42 m; at short berths the ship is as long as the berth. The last 60 m to its own quay don't count."""
from final import *
DOCK={(f[0],int(i)) for f in (l.strip().split('|') for l in open(HERE+'/lines.txt') if l.strip()) if f[2]=='dock' for i in f[1].split(',')}   # lies inside a dry dock: always touches
def port(a):
    k,ls=a; o=pickle.load(open(f'{OUT}/f/{k}.pkl','rb')); g=G(*P[k][1:]); d,x=load(k); out=[]
    idx=[i for i,t in enumerate(o['t'][:len(o['b'])]) if t]; W=[]
    for l in ls:
        w,t=l.split('|'); i=idx[int(w.split()[1])]; A=np.array([[float(z) for z in q.split(',')] for q in t.split()]); x_,y_=g.xy(A[:,0],A[:,1])
        W.append((w,i,np.c_[x_,y_,A[:,2]]))
    bx=[o['b'][i] for i in idx]; cx=np.mean([b[0] for b in bx]); cy=np.mean([b[1] for b in bx]); R_=max(math.hypot(b[0]-cx,b[1]-cy) for b in bx)+4200; r=5 if R_<6000 else 8
    M=Map(k,g,cx-R_,cy-R_,cx+R_,cy+R_,r,d,x)
    for w,i,A in W:
        if (k,i) in DOCK: continue
        b=o['b'][i]; L=min(345,b[4]*1.15) if b[4]<300 else 345; f=np.linspace(-L/2,L/2,24); s=np.array([-20,-7,7,20])
        F,S=[z.ravel() for z in np.meshgrid(f,s)]; h=np.radians(A[:,2])[:,None]; X=A[:,0][:,None]+np.sin(h)*F+np.cos(h)*S; Y=A[:,1][:,None]+np.cos(h)*F-np.sin(h)*S
        r_=((M.y1-Y)/r).astype(int); c_=((X-M.x0)/r).astype(int); in_=(r_>=0)&(r_<M.h)&(c_>=0)&(c_<M.w); T_=(np.where(in_,M.a[r_.clip(0,M.h-1),c_.clip(0,M.w-1)],1)==0).sum(1)
        off=np.hypot(A[:,0]-b[0],A[:,1]-b[1]); base=T_[off<30].max() if (off<30).any() else 0; bad=np.where(off<60,0,T_-np.where(off<300,base,0)); j=int(bad.argmax())
        out.append((w,int(bad[j]),int((bad>3).sum()),int(A[j,0]),int(A[j,1]),int(A[j,2]),int(off[j])))
    return k,out
if __name__=='__main__':
    q={}
    for l in open(OUT+'/turns.txt'):
        k=l.split()[0]
        if os.path.exists(f'{OUT}/f/{k}.pkl') and (len(sys.argv)<2 or k in sys.argv[1:]): q.setdefault(k,[]).append(l.strip())
    n=t=0; ports=set()
    with cf.ProcessPoolExecutor(4) as p:
        for k,o in p.map(port,q.items()):
            for w,b,m,X,Y,h,off in o:
                n+=1
                if b>3: t+=1; ports.add(k); print('%-22s worst %2d/96, %3d poses, at %d,%d course %d, %d m off'%(w,b,m,X,Y,h,off))
    print(n,'ways,',t,'touching, ports:',len(ports),' '.join(sorted(ports)))
