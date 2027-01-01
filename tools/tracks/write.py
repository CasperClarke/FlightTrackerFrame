import json,math,glob,gzip,collections,sys
d=json.load(open('/home/user/geo/routes.json')); R=d['res']; R.pop('KIS MIA')
TOL=float(sys.argv[1])
def simp(p):
    keep=[False]*len(p);keep[0]=keep[-1]=True;st=[(0,len(p)-1)]
    while st:
        a,b=st.pop()
        if b-a<2: continue
        c=math.cos(math.radians(p[a][1]/20000));bx,by=(p[b][0]-p[a][0])*c,p[b][1]-p[a][1];L=bx*bx+by*by;m=-1
        for i in range(a+1,b):
            x,y=(p[i][0]-p[a][0])*c,p[i][1]-p[a][1];t=0 if L==0 else max(0,min(1,(x*bx+y*by)/L));e=math.hypot(x-bx*t,y-by*t)
            if e>m:m,k=e,i
        if m*5.56>TOL: keep[k]=True;st+=[(a,k),(k,b)]
    return [q for q,k in zip(p,keep) if k]
def enc(v):
    v=~(v<<1) if v<0 else v<<1;s=''
    while v>=32: s+=chr((32|v&31)+63);v>>=5
    return s+chr(v+63)
o=['# The tracks of passenger trains, from the North American Rail Network (US DOT, FRA/BTS; public domain), by /home/user/work/route.py']+d['head'];pts=0;tot=0;seg=[]
S={h.split('\t')[0][2:]:h for h in d['head']}
def km(a,b): return math.hypot((a[0]-b[0])*math.cos(math.radians(a[1]/20000)),a[1]-b[1])*5e-5*111.195
for k,r in R.items():
    a,b=k.split(); r=[tuple(x) for x in r]; L=sum(km(x,y) for x,y in zip(r,r[1:]))
    q=simp(r);q=[x for i,x in enumerate(q) if i==0 or x!=q[i-1]]
    if len(q)<2: print('short',k); continue
    s='';la=lo=0
    for x,y in q: s+=enc(y*5-la)+enc(x*5-lo);la,lo=y*5,x*5
    o.append('ZT%s\t%s\t%s'%(a,b,s));pts+=len(q);tot+=L;seg+=list(zip(q,q[1:]))
open('/home/user/geo/z.txt','w',encoding='utf-8').write('\n'.join(o)+'\n')
print(len(R),'pieces',round(tot),'km',pts,'points',sum(len(x) for x in o if x.startswith('ZT')),'bytes')
if len(sys.argv)>2:
    cell=collections.defaultdict(list)
    for a,b in seg:
        m=max(1,int(max(abs(a[0]-b[0]),abs(a[1]-b[1]))/400));
        for c in {(int(a[0]+(b[0]-a[0])*j/m)//1000,int(a[1]+(b[1]-a[1])*j/m)//1000) for j in range(m+1)}: cell[c].append((a,b))
    D=collections.defaultdict(list)
    for t in [t for f in sorted(glob.glob('/home/user/rec/*'))[::5] for l in json.loads(gzip.open(f).read()).values() for t in l]:
        x,y=t['lon']*20000,t['lat']*20000;c=math.cos(math.radians(t['lat']));best=9e9
        for dx in(-1,0,1):
            for dy in(-1,0,1):
                for a,b in cell.get((int(x//1000)+dx,int(y//1000)+dy),()):
                    ax,ay,bx,by=(a[0]-x)*c,a[1]-y,(b[0]-x)*c,b[1]-y;vx,vy=bx-ax,by-ay;L=vx*vx+vy*vy;u=0 if L==0 else max(0,min(1,-(ax*vx+ay*vy)/L));best=min(best,math.hypot(ax+vx*u,ay+vy*u))
        D[t['provider']].append((best*5.56,t['trainID'],t['routeName'],t['trainState'],round(t['lat'],3),round(t['lon'],3),t['eventCode']))
    for p,l in D.items():
        l.sort();print(p,len(l),'median %.0f 90%% %.0f 97%% %.0f m'%(l[len(l)//2][0],l[int(len(l)*.9)][0],l[int(len(l)*.97)][0]),{x[1:] for x in l if x[0]>300 and x[3]!='Predeparture'})
